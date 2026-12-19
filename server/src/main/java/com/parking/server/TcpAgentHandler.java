package com.parking.server;

import com.parking.common.Json;
import com.parking.common.Protocol;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Traitement d'une connexion TCP d'un agent: REGISTER puis evenements. */
final class TcpAgentHandler implements Runnable {

    private final ParkingRegistry registry;
    private final Socket socket;

    TcpAgentHandler(ParkingRegistry registry, Socket socket) {
        this.registry = registry;
        this.socket = socket;
    }

    @Override
    public void run() {
        try (Socket s = socket;
             BufferedReader in = new BufferedReader(
                     new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(
                     new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true)) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                try {
                    Map<String, Object> msg = Json.parseObject(line);
                    String type = Json.getString(msg, "type", "");
                    String parkingId = Json.getString(msg, "parkingId", "?");
                    switch (type) {
                        case Protocol.MSG_REGISTER -> {
                            registry.registerAgent(parkingId,
                                    Json.getString(msg, "name", parkingId),
                                    Json.getString(msg, "city", "-"),
                                    Json.getInt(msg, "totalPlaces", 0),
                                    out);
                            System.out.println("TCP <- REGISTER de " + parkingId);
                        }
                        case Protocol.MSG_EVENT -> {
                            System.out.printf("TCP <- EVENEMENT %s de %s%n",
                                    Json.getString(msg, "eventType", "?"), parkingId);
                            registry.applyAgentEvent(msg, out);
                        }
                        default -> System.out.println("TCP <- message inconnu de " + parkingId);
                    }
                } catch (Exception parseEx) {
                    System.err.println("Ligne TCP invalide ignoree: " + parseEx.getMessage());
                }
            }
        } catch (Exception e) {
            System.err.println("Connexion agent TCP fermee: " + e.getMessage());
        }
    }
}
