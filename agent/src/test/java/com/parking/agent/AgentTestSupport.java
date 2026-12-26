package com.parking.agent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Aides de test pour le module agent: fichiers de configuration temporaires. */
final class AgentTestSupport {

    private AgentTestSupport() {
    }

    /** Fichier de configuration ecrit dans un repertoire temporaire puis charge. */
    static AgentConfig config(Path tempDir, Properties props) throws IOException {
        Path file = Files.createTempFile(tempDir, "agent-", ".properties");
        try (var out = Files.newOutputStream(file)) {
            props.store(out, "tests agent");
        }
        return AgentConfig.load(file.toString());
    }

    /** Configuration deterministe: probabilites nulles, pas de maintenance ni de coupure. */
    static AgentConfig deterministic(Path tempDir, int totalPlaces, String host, int tcpPort, int udpPort)
            throws IOException {
        Properties p = base(totalPlaces);
        if (host != null) {
            p.setProperty("server.host", host);
        }
        if (tcpPort > 0) {
            p.setProperty("server.tcp.port", String.valueOf(tcpPort));
        }
        if (udpPort > 0) {
            p.setProperty("server.udp.port", String.valueOf(udpPort));
        }
        return config(tempDir, p);
    }

    static Properties base(int totalPlaces) {
        Properties p = new Properties();
        p.setProperty("agent.parkingId", "PARKING_01");
        p.setProperty("agent.parkingName", "Parking Test");
        p.setProperty("agent.city", "Casablanca");
        p.setProperty("agent.totalPlaces", String.valueOf(totalPlaces));
        p.setProperty("server.host", "127.0.0.1");
        p.setProperty("agent.state.interval.ms", "100");
        p.setProperty("agent.sim.tick.ms", "100");
        p.setProperty("agent.sim.arrival.prob", "0");
        p.setProperty("agent.sim.departure.prob", "0");
        p.setProperty("agent.sim.anomaly.prob", "0");
        p.setProperty("agent.maintenance.every.ms", "0");
        p.setProperty("agent.outage.enabled", "false");
        return p;
    }
}
