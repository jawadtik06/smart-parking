package com.parking.agent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests du chargement de la configuration d'un agent. */
class AgentConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void chargeLesValeursDuFichier() throws Exception {
        Properties p = AgentTestSupport.base(12);
        p.setProperty("agent.parkingId", "PARKING_07");
        p.setProperty("agent.parkingName", "Parking Maamoura");
        p.setProperty("agent.city", "Rabat");
        p.setProperty("server.host", "10.0.0.5");
        p.setProperty("server.udp.port", "6100");
        p.setProperty("server.tcp.port", "6101");
        p.setProperty("agent.state.interval.ms", "1500");
        p.setProperty("agent.sim.tick.ms", "700");
        p.setProperty("agent.sim.arrival.prob", "0.9");
        p.setProperty("agent.sim.departure.prob", "0.1");
        p.setProperty("agent.sim.anomaly.prob", "0.02");
        p.setProperty("agent.maintenance.every.ms", "45000");
        p.setProperty("agent.outage.enabled", "true");
        p.setProperty("agent.outage.duration.ms", "18000");
        p.setProperty("agent.outage.every.ms", "45000");
        AgentConfig c = AgentTestSupport.config(tempDir, p);
        assertEquals("PARKING_07", c.parkingId);
        assertEquals("Parking Maamoura", c.parkingName);
        assertEquals("Rabat", c.city);
        assertEquals(12, c.totalPlaces);
        assertEquals("10.0.0.5", c.serverHost);
        assertEquals(6100, c.udpPort);
        assertEquals(6101, c.tcpPort);
        assertEquals(1500, c.stateIntervalMs);
        assertEquals(700, c.simTickMs);
        assertEquals(0.9, c.arrivalProb);
        assertEquals(0.1, c.departureProb);
        assertEquals(0.02, c.anomalyProb);
        assertEquals(45000, c.maintenanceEveryMs);
        assertTrue(c.outageEnabled);
        assertEquals(18000, c.outageDurationMs);
        assertEquals(45000, c.outageEveryMs);
    }

    @Test
    void valeursParDefautPourUnFichierVide() throws Exception {
        AgentConfig c = AgentTestSupport.config(tempDir, new Properties());
        assertEquals("PARKING_01", c.parkingId);
        assertEquals("Parking PARKING_01", c.parkingName);
        assertEquals("Casablanca", c.city);
        assertEquals(40, c.totalPlaces);
        assertEquals("localhost", c.serverHost);
        assertEquals(6000, c.udpPort);
        assertEquals(6001, c.tcpPort);
        assertEquals(2000, c.stateIntervalMs);
        assertEquals(1500, c.simTickMs);
        assertEquals(0.35, c.arrivalProb);
        assertEquals(0.25, c.departureProb);
        assertEquals(0.01, c.anomalyProb);
        assertEquals(300000, c.maintenanceEveryMs);
        assertEquals(false, c.outageEnabled);
        assertEquals(15000, c.outageDurationMs);
        assertEquals(60000, c.outageEveryMs);
    }

    @Test
    void fichierIntrouvableLeveUneErreurExplicite() {
        IOException e = assertThrows(IOException.class,
                () -> AgentConfig.load(tempDir.resolve("absent.properties").toString()));
        assertTrue(e.getMessage().contains("introuvable"));
    }

    @Test
    void valeurNumeriqueInvalideLeveUneErreur() throws Exception {
        Properties p = AgentTestSupport.base(5);
        p.setProperty("agent.totalPlaces", "pas-un-nombre");
        Path file = Files.createTempFile(tempDir, "agent-", ".properties");
        try (var out = Files.newOutputStream(file)) {
            p.store(out, "invalide");
        }
        assertThrows(NumberFormatException.class, () -> AgentConfig.load(file.toString()));
    }
}
