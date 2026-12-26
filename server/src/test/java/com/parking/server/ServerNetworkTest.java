package com.parking.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests d'integration des threads reseau du serveur: boucle UDP bloquante qui
 * survit aux trames invalides, et serveur TCP multi-connexions qui traite
 * REGISTER/EVENT puis renvoie SYNC et les commandes sur le meme canal.
 */
class ServerNetworkTest {

    @TempDir
    Path tempDir;

    private static int freeTcpPort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    private static int freeUdpPort() throws IOException {
        try (DatagramSocket s = new DatagramSocket()) {
            return s.getLocalPort();
        }
    }

    private static void awaitTrue(long timeoutMs, java.util.function.BooleanSupplier condition)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        assertTrue(condition.getAsBoolean(), "condition non atteinte dans le delai imparti");
    }

    @Test
    void threadUDPAppliqueLesEtatsEtSurvitAuxTramesInvalides() throws Exception {
        ServerConfig config = TestSupport.serverConfig(tempDir, 20000, 0.8);
        ParkingRegistry registry = new ParkingRegistry(config);
        registry.registerAgent("PARKING_01", "Parking Test", "Ville", 5,
                new PrintWriter(new java.io.StringWriter(), true));

        int port = freeUdpPort();
        UdpReceiverThread udp = new UdpReceiverThread(registry, port);
        udp.start();
        try {
            try (DatagramSocket sender = new DatagramSocket()) {
                InetAddress host = InetAddress.getByName("127.0.0.1");
                byte[] garbage = "ceci n'est pas du json".getBytes(StandardCharsets.UTF_8);
                sender.send(new DatagramPacket(garbage, garbage.length, host, port));
                byte[] empty = "{}".getBytes(StandardCharsets.UTF_8);
                sender.send(new DatagramPacket(empty, empty.length, host, port));

                Map<String, Object> state = new LinkedHashMap<>();
                state.put("type", "STATE");
                state.put("parkingId", "PARKING_01");
                state.put("occupiedIds", List.of("P001", "P002"));
                byte[] payload = com.parking.common.Json.write(state).getBytes(StandardCharsets.UTF_8);
                sender.send(new DatagramPacket(payload, payload.length, host, port));

                awaitTrue(5000, () -> {
                    try {
                        return registry.parkingDto("PARKING_01").getOccupiedPlaces() == 2;
                    } catch (Exception e) {
                        return false;
                    }
                });

                Map<String, Object> bye = new LinkedHashMap<>();
                bye.put("type", "BYE");
                bye.put("parkingId", "PARKING_01");
                byte[] byeBytes = com.parking.common.Json.write(bye).getBytes(StandardCharsets.UTF_8);
                sender.send(new DatagramPacket(byeBytes, byeBytes.length, host, port));
                awaitTrue(5000, () -> {
                    try {
                        return "OFFLINE".equals(registry.parkingDto("PARKING_01").getAgentStatus());
                    } catch (Exception e) {
                        return false;
                    }
                });
            }
        } finally {
            udp.shutdown();
        }
    }

    @Test
    void serveurTCPEnregistreLAgentRenvoieSYNCEtCommandes() throws Exception {
        ServerConfig config = TestSupport.serverConfig(tempDir, 20000, 0.8);
        ParkingRegistry registry = new ParkingRegistry(config);
        int port = freeTcpPort();
        TcpAcceptorThread tcp = new TcpAcceptorThread(registry, port);
        tcp.start();
        try {
            try (Socket socket = new Socket("127.0.0.1", port);
                 BufferedReader in = new BufferedReader(new InputStreamReader(
                         socket.getInputStream(), StandardCharsets.UTF_8));
                 PrintWriter out = new PrintWriter(new OutputStreamWriter(
                         socket.getOutputStream(), StandardCharsets.UTF_8), true)) {

                out.println("ligne invalide: pas du JSON"); // ignoree, la connexion survit
                out.println("{\"type\":\"INCONNU\",\"parkingId\":\"PARKING_01\"}"); // type ignore

                out.println("{\"type\":\"REGISTER\",\"parkingId\":\"PARKING_01\","
                        + "\"name\":\"Parking Test\",\"city\":\"Ville\",\"totalPlaces\":4}");
                awaitTrue(5000, () -> {
                    try {
                        return registry.parkingDto("PARKING_01").getTotalPlaces() == 4;
                    } catch (Exception e) {
                        return false;
                    }
                });

                // SYNC renvoye sur le meme canal apres l'enregistrement.
                String sync = in.readLine();
                assertNotNull(sync);
                assertTrue(sync.contains("\"action\":\"SYNC\""));

                out.println("{\"type\":\"EVENT\",\"parkingId\":\"PARKING_01\","
                        + "\"eventType\":\"ANOMALY\",\"message\":\"capteur defectueux\","
                        + "\"timestamp\":\"" + LocalDateTime.now() + "\"}");
                awaitTrue(5000, () -> registry.activeAlerts().stream().anyMatch(
                        a -> "ANOMALY".equals(a.getAlertType())));

                // Deuxieme agent sur une connexion distincte: multi-connexions simultanees.
                try (Socket second = new Socket("127.0.0.1", port);
                     BufferedReader in2 = new BufferedReader(new InputStreamReader(
                             second.getInputStream(), StandardCharsets.UTF_8));
                     PrintWriter out2 = new PrintWriter(new OutputStreamWriter(
                             second.getOutputStream(), StandardCharsets.UTF_8), true)) {
                    out2.println("{\"type\":\"REGISTER\",\"parkingId\":\"PARKING_02\","
                            + "\"name\":\"Deuxieme\",\"city\":\"Autre\",\"totalPlaces\":2}");
                    String sync2 = in2.readLine();
                    assertNotNull(sync2);
                    assertTrue(sync2.contains("\"action\":\"SYNC\""));
                    awaitTrue(5000, () -> {
                        try {
                            return registry.parkingDtos().size() == 2;
                        } catch (Exception e) {
                            return false;
                        }
                    });
                }
            }
        } finally {
            tcp.shutdown();
        }
    }

    @Test
    void threadsDArretTerminentSansLancer() throws Exception {
        ServerConfig config = TestSupport.serverConfig(tempDir, 20000, 0.8);
        ParkingRegistry registry = new ParkingRegistry(config);
        UdpReceiverThread udp = new UdpReceiverThread(registry, freeUdpPort());
        TcpAcceptorThread tcp = new TcpAcceptorThread(registry, freeTcpPort());
        InactivityMonitor monitor = new InactivityMonitor(registry, 50);
        udp.start();
        tcp.start();
        monitor.start();
        Thread.sleep(150);
        udp.shutdown();
        tcp.shutdown();
        monitor.shutdown();
        TimeUnit.MILLISECONDS.sleep(200);
        assertTrue(!udp.isAlive() || udp.isInterrupted());
        assertTrue(!tcp.isAlive() || tcp.isInterrupted());
        assertEquals(0, registry.parkingDtos().size());
    }
}
