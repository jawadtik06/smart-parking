package com.parking.agent;

import java.util.concurrent.LinkedBlockingQueue;

/**
 * Point d'entree d'un agent de parking.
 * Usage: java com.parking.agent.ParkingAgent config/agent-01.properties
 */
public final class ParkingAgent {

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: java com.parking.agent.ParkingAgent <fichier-configuration.properties>");
            System.exit(2);
        }
        AgentConfig config = AgentConfig.load(args[0]);
        AgentState state = new AgentState(config);

        System.out.printf("Demarrage agent %s (%s, %s) - %d places, serveur %s UDP:%d TCP:%d%n",
                config.parkingId, config.parkingName, config.city, config.totalPlaces,
                config.serverHost, config.udpPort, config.tcpPort);

        java.util.concurrent.BlockingQueue<String> events = new LinkedBlockingQueue<>();

        SimulationThread simulation = new SimulationThread(state, events);
        UdpStateSender udp = new UdpStateSender(state);
        TcpEventLink tcp = new TcpEventLink(state, events);

        // Le lien TCP (identification REGISTER) demarre avant les emissions UDP
        // afin que le serveur connaisse le parking des le premier etat transmis.
        tcp.start();
        try {
            Thread.sleep(700);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        simulation.start();
        udp.start();

        OutageSimulator outage = null;
        if (config.outageEnabled) {
            outage = new OutageSimulator(state);
            outage.start();
        }
        final OutageSimulator outageRef = outage;

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            simulation.shutdown();
            udp.shutdown();
            tcp.shutdown();
            if (outageRef != null) {
                outageRef.shutdown();
            }
            udp.sendBye();
            System.out.println("Agent " + config.parkingId + " arrete.");
        }));

        Thread.currentThread().join();
    }
}
