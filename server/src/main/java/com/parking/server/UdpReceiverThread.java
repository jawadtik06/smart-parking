package com.parking.server;

import com.parking.common.Json;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Thread de reception UDP: boucle bloquante sur le socket, chaque trame
 * d'etat est parsee puis appliquee au registre des parkings.
 */
public final class UdpReceiverThread extends Thread {

    private final ParkingRegistry registry;
    private final int port;
    private volatile boolean running = true;

    public UdpReceiverThread(ParkingRegistry registry, int port) {
        super("udp-receiver");
        this.registry = registry;
        this.port = port;
    }

    public void shutdown() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket(port)) {
            System.out.println("Reception UDP activee sur le port " + port);
            byte[] buffer = new byte[65507];
            while (running) {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                String payload = new String(packet.getData(), packet.getOffset(),
                        packet.getLength(), StandardCharsets.UTF_8);
                try {
                    Map<String, Object> msg = Json.parseObject(payload);
                    System.out.printf("UDP <- %s (%d octets)%n",
                            Json.getString(msg, "parkingId", "?"), payload.length());
                    registry.applyAgentMessage(msg);
                } catch (Exception e) {
                    System.err.println("Trame UDP invalide ignoree: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            if (running) {
                System.err.println("Socket UDP interrompu: " + e.getMessage());
            }
        }
    }
}
