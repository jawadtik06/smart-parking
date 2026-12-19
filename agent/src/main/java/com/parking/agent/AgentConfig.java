package com.parking.agent;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Configuration d'un agent, chargee depuis un fichier .properties. */
public final class AgentConfig {

    public final String parkingId;
    public final String parkingName;
    public final String city;
    public final int totalPlaces;
    public final String serverHost;
    public final int udpPort;
    public final int tcpPort;
    public final long stateIntervalMs;
    public final long simTickMs;
    public final double arrivalProb;
    public final double departureProb;
    public final double anomalyProb;
    public final long maintenanceEveryMs;
    public final boolean outageEnabled;
    public final long outageDurationMs;
    public final long outageEveryMs;

    private AgentConfig(Properties p) {
        this.parkingId = p.getProperty("agent.parkingId", "PARKING_01");
        this.parkingName = p.getProperty("agent.parkingName", "Parking " + parkingId);
        this.city = p.getProperty("agent.city", "Casablanca");
        this.totalPlaces = intOf(p, "agent.totalPlaces", 40);
        this.serverHost = p.getProperty("server.host", "localhost");
        this.udpPort = intOf(p, "server.udp.port", 6000);
        this.tcpPort = intOf(p, "server.tcp.port", 6001);
        this.stateIntervalMs = longOf(p, "agent.state.interval.ms", 2000);
        this.simTickMs = longOf(p, "agent.sim.tick.ms", 1500);
        this.arrivalProb = doubleOf(p, "agent.sim.arrival.prob", 0.35);
        this.departureProb = doubleOf(p, "agent.sim.departure.prob", 0.25);
        this.anomalyProb = doubleOf(p, "agent.sim.anomaly.prob", 0.01);
        this.maintenanceEveryMs = longOf(p, "agent.maintenance.every.ms", 300000);
        this.outageEnabled = Boolean.parseBoolean(p.getProperty("agent.outage.enabled", "false"));
        this.outageDurationMs = longOf(p, "agent.outage.duration.ms", 15000);
        this.outageEveryMs = longOf(p, "agent.outage.every.ms", 60000);
    }

    public static AgentConfig load(String path) throws IOException {
        Properties p = new Properties();
        Path file = Path.of(path);
        try (InputStream in = Files.exists(file) ? new FileInputStream(file.toFile())
                : AgentConfig.class.getResourceAsStream("/" + path)) {
            if (in == null) {
                throw new IOException("Fichier de configuration introuvable: " + path);
            }
            p.load(in);
        }
        return new AgentConfig(p);
    }

    private static int intOf(Properties p, String k, int def) {
        String v = p.getProperty(k);
        return v == null ? def : Integer.parseInt(v.trim());
    }

    private static long longOf(Properties p, String k, long def) {
        String v = p.getProperty(k);
        return v == null ? def : Long.parseLong(v.trim());
    }

    private static double doubleOf(Properties p, String k, double def) {
        String v = p.getProperty(k);
        return v == null ? def : Double.parseDouble(v.trim());
    }
}
