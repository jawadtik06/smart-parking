package com.parking.agent;

import com.parking.common.Json;
import com.parking.common.Protocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests des threads de l'agent: emission UDP periodique (suspendue pendant
 * une coupure), message BYE a l'arret, simulation sans probabilite et
 * simulateur de coupures.
 */
class AgentThreadsTest {

    @TempDir
    Path tempDir;

    private static void awaitTrue(long timeoutMs, java.util.function.BooleanSupplier c)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (c.getAsBoolean()) {
                return;
            }
            Thread.sleep(25);
        }
        assertTrue(c.getAsBoolean(), "condition non atteinte dans le delai imparti");
    }

    @Test
    void emetteurUDPTransmetLEtatPuisSuspendPendantLaCoupure() throws Exception {
        try (DatagramSocket receiver = new DatagramSocket(new java.net.InetSocketAddress("127.0.0.1", 0))) {
            int port = receiver.getLocalPort();
            receiver.setSoTimeout(500);
            AgentConfig config = AgentTestSupport.deterministic(tempDir, 4, "127.0.0.1", 0, port);
            AgentState state = new AgentState(config);
            UdpStateSender udp = new UdpStateSender(state);
            udp.start();
            try {
                awaitTrue(5000, () -> receiveState(receiver, "PARKING_01") != null);

                state.setCommunicationEnabled(false);
                long quietDeadline = System.currentTimeMillis() + 700;
                boolean receivedDuringOutage = false;
                while (System.currentTimeMillis() < quietDeadline) {
                    if (receiveState(receiver, "PARKING_01") != null) {
                        receivedDuringOutage = true;
                        break;
                    }
                    Thread.sleep(50);
                }
                assertFalse(receivedDuringOutage, "aucune trame ne doit partir pendant la coupure");

                state.setCommunicationEnabled(true);
                awaitTrue(5000, () -> receiveState(receiver, "PARKING_01") != null);
            } finally {
                udp.shutdown();
            }
        }
    }

    private static Map<String, Object> receiveState(DatagramSocket receiver, String parkingId) {
        try {
            byte[] buffer = new byte[65507];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            receiver.receive(packet);
            String payload = new String(packet.getData(), packet.getOffset(),
                    packet.getLength(), StandardCharsets.UTF_8);
            Map<String, Object> msg = Json.parseObject(payload);
            return parkingId.equals(msg.get("parkingId")) ? msg : null;
        } catch (Exception e) {
            return null;
        }
    }

    @Test
    void messageBYEEnvoyeALArret() throws Exception {
        try (DatagramSocket receiver = new DatagramSocket(new java.net.InetSocketAddress("127.0.0.1", 0))) {
            int port = receiver.getLocalPort();
            receiver.setSoTimeout(500);
            AgentConfig config = AgentTestSupport.deterministic(tempDir, 4, "127.0.0.1", 0, port);
            AgentState state = new AgentState(config);
            UdpStateSender udp = new UdpStateSender(state);
            udp.sendBye();
            byte[] buffer = new byte[1024];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            receiver.receive(packet);
            String payload = new String(packet.getData(), packet.getOffset(),
                    packet.getLength(), StandardCharsets.UTF_8);
            Map<String, Object> msg = Json.parseObject(payload);
            assertEquals("BYE", msg.get("type"));
            assertEquals("PARKING_01", msg.get("parkingId"));
        }
    }

    @Test
    void simulationSansProbabilitesNEmetAucunEvenement() throws Exception {
        AgentConfig config = AgentTestSupport.deterministic(tempDir, 5, null, 0, 0);
        AgentState state = new AgentState(config);
        LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
        SimulationThread sim = new SimulationThread(state, queue);
        sim.start();
        try {
            Thread.sleep(500);
            assertTrue(sim.isAlive());
            assertEquals(0, queue.size());
        } finally {
            sim.shutdown();
        }
        awaitTrue(3000, () -> !sim.isAlive());
    }

    @Test
    void evenementMaintenanceEmisPeriodiquement() throws Exception {
        AgentState state = new AgentState(maintenanceConfig());
        LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
        SimulationThread sim = new SimulationThread(state, queue);
        sim.start();
        try {
            String event = queue.poll(10, TimeUnit.SECONDS);
            assertTrue(event != null && event.contains("\"eventType\":\"MAINTENANCE\""),
                    "un evenement MAINTENANCE doit etre emis periodiquement");
            Map<String, Object> parsed = Json.parseObject(event);
            assertEquals(Protocol.MSG_EVENT, parsed.get("type"));
            assertEquals("PARKING_01", parsed.get("parkingId"));
        } finally {
            sim.shutdown();
        }
    }

    private AgentConfig maintenanceConfig() throws IOException {
        java.util.Properties p = AgentTestSupport.base(5);
        p.setProperty("agent.maintenance.every.ms", "100");
        p.setProperty("agent.sim.tick.ms", "50");
        return AgentTestSupport.config(tempDir, p);
    }

    @Test
    void simulateurDeCoupuresBasculeEtRetablit() throws Exception {
        java.util.Properties p = AgentTestSupport.base(4);
        p.setProperty("agent.outage.enabled", "true");
        p.setProperty("agent.outage.every.ms", "100");
        p.setProperty("agent.outage.duration.ms", "80");
        AgentState state = new AgentState(AgentTestSupport.config(tempDir, p));
        OutageSimulator outage = new OutageSimulator(state);
        outage.start();
        try {
            awaitTrue(5000, () -> !state.isCommunicationEnabled());
            awaitTrue(5000, state::isCommunicationEnabled);
        } finally {
            outage.shutdown();
        }
    }
}
