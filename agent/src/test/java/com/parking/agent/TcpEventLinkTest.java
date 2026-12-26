package com.parking.agent;

import com.parking.common.Json;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du lien TCP de l'agent, en particulier la correction documentee au
 * chapitre Bilan: apres une coupure cote serveur, l'agent detecte la mort du
 * canal, se reconnecte et renvoie REGISTER au lieu de rester muet.
 */
class TcpEventLinkTest {

    @TempDir
    Path tempDir;

    private static final class FakeServer implements AutoCloseable {
        final ServerSocket serverSocket;
        final List<Socket> sockets = new CopyOnWriteArrayList<>();
        final List<String> lines = new CopyOnWriteArrayList<>();
        private volatile boolean accepting = true;

        FakeServer() throws IOException {
            this(0);
        }

        FakeServer(int port) throws IOException {
            this.serverSocket = new ServerSocket(port);
            Thread acceptor = new Thread(() -> {
                while (accepting) {
                    try {
                        Socket s = serverSocket.accept();
                        sockets.add(s);
                        Thread reader = new Thread(() -> read(s), "fake-server-reader");
                        reader.setDaemon(true);
                        reader.start();
                    } catch (IOException closed) {
                        return;
                    }
                }
            }, "fake-server-acceptor");
            acceptor.setDaemon(true);
            acceptor.start();
        }

        private void read(Socket s) {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(
                    s.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    lines.add(line);
                }
            } catch (IOException ignored) {
                // socket fermee par le test
            }
        }

        /** Envoie une commande JSON a toutes les connexions ouvertes. */
        void send(String json) {
            for (Socket s : sockets) {
                try {
                    PrintWriter out = new PrintWriter(new OutputStreamWriter(
                            s.getOutputStream(), StandardCharsets.UTF_8), true);
                    out.println(json);
                } catch (IOException ignored) {
                    // connexion deja fermee
                }
            }
        }

        long count(String needle) {
            return lines.stream().filter(l -> l.contains(needle)).count();
        }

        boolean await(long timeoutMs, long expected, String needle) throws InterruptedException {
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < deadline) {
                if (count(needle) >= expected) {
                    return true;
                }
                Thread.sleep(50);
            }
            return count(needle) >= expected;
        }

        @Override
        public void close() {
            accepting = false;
            for (Socket s : sockets) {
                try {
                    s.close();
                } catch (IOException ignored) {
                    // deja fermee
                }
            }
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // deja ferme
            }
        }
    }

    private static String eventJson(String eventType) {
        return "{\"type\":\"EVENT\",\"parkingId\":\"PARKING_01\","
                + "\"eventType\":\"" + eventType + "\",\"message\":\"test\"}";
    }

    private static void awaitTrue(long timeoutMs, java.util.function.BooleanSupplier c)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (c.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        assertTrue(c.getAsBoolean(), "condition non atteinte dans le delai imparti");
    }

    @Test
    void enregistrementPuisTransmissionDEvenements() throws Exception {
        try (FakeServer server = new FakeServer()) {
            AgentConfig config = AgentTestSupport.deterministic(tempDir, 4,
                    "127.0.0.1", server.serverSocket.getLocalPort(), 0);
            AgentState state = new AgentState(config);
            LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
            TcpEventLink link = new TcpEventLink(state, queue);
            link.start();
            try {
                assertTrue(server.await(5000, 1, "\"type\":\"REGISTER\""));
                assertTrue(server.await(5000, 1, "\"parkingId\":\"PARKING_01\""));

                queue.put(eventJson("FULL"));
                assertTrue(server.await(5000, 1, "\"eventType\":\"FULL\""));
                queue.put(eventJson("ANOMALY"));
                assertTrue(server.await(5000, 1, "\"eventType\":\"ANOMALY\""));

                // Commande serveur -> agent appliquee (SYNC puis RESERVE place).
                server.send("{\"type\":\"CMD\",\"action\":\"SYNC\",\"reservedPlaces\":[\"P001\"]}");
                awaitTrue(5000, () -> state.reservedCount() == 1);
                server.send("{\"type\":\"CMD\",\"action\":\"RESERVE_PLACE\",\"placeId\":\"P002\"}");
                awaitTrue(5000, () -> state.reservedCount() == 2);
                server.send("{\"type\":\"CMD\",\"action\":\"CANCEL_PLACE\",\"placeId\":\"P002\"}");
                awaitTrue(5000, () -> state.reservedCount() == 1);
            } finally {
                link.shutdown();
            }
        }
    }

    @Test
    void reconnexionAvecNouveauREGISTERApresFermetureCoteServeur() throws Exception {
        try (FakeServer server = new FakeServer()) {
            AgentConfig config = AgentTestSupport.deterministic(tempDir, 4,
                    "127.0.0.1", server.serverSocket.getLocalPort(), 0);
            AgentState state = new AgentState(config);
            LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
            TcpEventLink link = new TcpEventLink(state, queue);
            link.start();
            try {
                assertTrue(server.await(5000, 1, "\"type\":\"REGISTER\""), "premier REGISTER attendu");

                // Le serveur central redemarre: il ferme brutalement toutes les connexions.
                for (Socket s : List.copyOf(server.sockets)) {
                    try {
                        s.close();
                    } catch (IOException ignored) {
                        // fermeture
                    }
                }
                server.sockets.clear();
                server.lines.clear();

                // Correctif documente: nouvel REGISTER apres reconnexion automatique.
                assertTrue(server.await(15000, 1, "\"type\":\"REGISTER\""),
                        "l'agent doit se reenregistrer apres la fermeture du canal TCP");

                // Les evenements emis apres la reconnexion transitent a nouveau.
                queue.put(eventJson("MAINTENANCE"));
                assertTrue(server.await(5000, 1, "\"eventType\":\"MAINTENANCE\""));
            } finally {
                link.shutdown();
            }
        }
    }

    @Test
    void evenementsNonPerdusPendantUneCoupureSimulee() throws Exception {
        try (FakeServer server = new FakeServer()) {
            AgentConfig config = AgentTestSupport.deterministic(tempDir, 4,
                    "127.0.0.1", server.serverSocket.getLocalPort(), 0);
            AgentState state = new AgentState(config);
            LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
            TcpEventLink link = new TcpEventLink(state, queue);
            link.start();
            try {
                assertTrue(server.await(5000, 1, "\"type\":\"REGISTER\""));

                state.setCommunicationEnabled(false);
                queue.put(eventJson("ANOMALY"));
                // Rien ne doit partir pendant la coupure simulee.
                Thread.sleep(800);
                assertEquals(0, server.count("\"eventType\":\"ANOMALY\""));

                state.setCommunicationEnabled(true);
                assertTrue(server.await(8000, 1, "\"eventType\":\"ANOMALY\""),
                        "l'evenement mis en attente doit etre transmis au retablissement");
            } finally {
                link.shutdown();
            }
        }
    }

    @Test
    void serveurInjoignablePuisDisponible() throws Exception {
        try (FakeServer bootstrap = new FakeServer()) {
            bootstrap.close(); // occupe puis libere un port libre
            int port = bootstrap.serverSocket.getLocalPort();
            AgentConfig config = AgentTestSupport.deterministic(tempDir, 4, "127.0.0.1", port, 0);
            AgentState state = new AgentState(config);
            LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
            TcpEventLink link = new TcpEventLink(state, queue);
            link.start();
            try {
                // Aucun serveur: le lien doit rester vivant sans terminer le processus de test.
                assertTrue(link.isAlive());
                queue.put(eventJson("FULL"));

                // Le serveur demarre ensuite: reconnexion puis livraison de l'evenement attendu.
                try (FakeServer server = new FakeServer(port)) {
                    assertTrue(server.await(15000, 1, "\"type\":\"REGISTER\""));
                    assertTrue(server.await(15000, 1, "\"eventType\":\"FULL\""));
                }
            } finally {
                link.shutdown();
            }
        }
    }

    /** Variante bindant un port precis (serveur demarre plus tard). */

    @Test
    void arretPropreDuLienTCP() throws Exception {
        try (FakeServer server = new FakeServer()) {
            AgentConfig config = AgentTestSupport.deterministic(tempDir, 4,
                    "127.0.0.1", server.serverSocket.getLocalPort(), 0);
            AgentState state = new AgentState(config);
            TcpEventLink link = new TcpEventLink(state, new LinkedBlockingQueue<>());
            link.start();
            assertTrue(server.await(5000, 1, "\"type\":\"REGISTER\""));
            link.shutdown();
            awaitTrue(3000, () -> !link.isAlive());
            assertNotNull(server.serverSocket);
        }
    }
}
