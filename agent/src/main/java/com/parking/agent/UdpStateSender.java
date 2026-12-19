package com.parking.agent;

import com.parking.common.Json;
import com.parking.common.Protocol;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thread d'emission UDP: transmet periodiquement l'etat du parking
 * (occupation, disponibilites) au serveur central.
 */
public final class UdpStateSender extends Thread {

    private final AgentState state;
    private volatile boolean running = true;

    public UdpStateSender(AgentState state) {
        super("udp-" + state.config().parkingId);
        setDaemon(true);
        this.state = state;
    }

    public void shutdown() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket()) {
            InetAddress target = InetAddress.getByName(state.config().serverHost);
            while (running) {
                try {
                    if (state.isCommunicationEnabled()) {
                        byte[] payload = state.buildStateJson().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        DatagramPacket packet = new DatagramPacket(
                                payload, payload.length, target, state.config().udpPort);
                        socket.send(packet);
                        System.out.printf("[%s] UDP -> etat transmis (%d octets): %d/%d occupees%n",
                                LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                                payload.length, state.occupiedCount(), state.config().totalPlaces);
                    } else {
                        System.out.println("[" + state.config().parkingId + "] UDP suspendu (coupure simulee)");
                    }
                    Thread.sleep(state.config().stateIntervalMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception e) {
                    System.err.println("Erreur emission UDP: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            System.err.println("Socket UDP indisponible: " + e.getMessage());
        }
    }

    /** Message de deregistrement envoye a l'arret propre de l'agent. */
    public void sendBye() {
        try (DatagramSocket socket = new DatagramSocket()) {
            Map<String, Object> msg = new LinkedHashMap<>();
            msg.put("type", "BYE");
            msg.put("parkingId", state.config().parkingId);
            byte[] payload = Json.write(msg).getBytes(java.nio.charset.StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName(state.config().serverHost), state.config().udpPort));
        } catch (Exception ignored) {
            // meilleur effort
        }
    }
}
