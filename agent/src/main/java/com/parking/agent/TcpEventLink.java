package com.parking.agent;

import com.parking.common.Json;
import com.parking.common.Protocol;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Thread TCP de l'agent: connexion persistante au serveur central pour
 * l'identification (REGISTER), l'envoi des evenements importants et la
 * reception des commandes de reservation. Un thread lecteur dedie consomme
 * les commandes serveur -> agent sur la meme socket.
 */
public final class TcpEventLink extends Thread {

    private final AgentState state;
    private final BlockingQueue<String> eventQueue;
    private volatile boolean running = true;
    private Socket socket;
    private PrintWriter out;

    public TcpEventLink(AgentState state, BlockingQueue<String> eventQueue) {
        super("tcp-" + state.config().parkingId);
        setDaemon(true);
        this.state = state;
        this.eventQueue = eventQueue;
    }

    public void shutdown() {
        running = false;
        interrupt();
        closeSocket();
    }

    @Override
    public void run() {
        while (running) {
            try (Socket s = new Socket(state.config().serverHost, state.config().tcpPort)) {
                this.socket = s;
                this.out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));

                sendRegister();
                Thread reader = new Thread(() -> readCommands(in), "tcp-read-" + state.config().parkingId);
                reader.setDaemon(true);
                reader.start();

                while (running) {
                    String event = eventQueue.poll(500, TimeUnit.MILLISECONDS);
                    if (event != null && state.isCommunicationEnabled()) {
                        out.println(event);
                        Map<String, Object> parsed = Json.parseObject(event);
                        System.out.printf("[%s] TCP -> evenement %s transmis%n",
                                LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                                Json.getString(parsed, "eventType", "?"));
                    }
                }
                reader.interrupt();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                System.err.println("[" + state.config().parkingId + "] TCP deconnecte (" + e.getMessage()
                        + "), nouvelle tentative dans 3 s");
                closeSocket();
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private void sendRegister() {
        Map<String, Object> reg = new java.util.LinkedHashMap<>();
        reg.put("type", Protocol.MSG_REGISTER);
        reg.put("parkingId", state.config().parkingId);
        reg.put("name", state.config().parkingName);
        reg.put("city", state.config().city);
        reg.put("totalPlaces", state.config().totalPlaces);
        out.println(Json.write(reg));
        System.out.println("[" + state.config().parkingId + "] TCP -> REGISTER transmis au serveur");
    }

    private void readCommands(BufferedReader in) {
        try {
            String line;
            while (running && (line = in.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                Map<String, Object> cmd = Json.parseObject(line);
                String type = Json.getString(cmd, "type", "");
                if ("CMD".equals(type)) {
                    String action = Json.getString(cmd, "action", "");
                    String placeId = Json.getString(cmd, "placeId", null);
                    List<String> reserved = null;
                    Object raw = cmd.get("reservedPlaces");
                    if (raw instanceof List<?> l) {
                        reserved = new ArrayList<>();
                        for (Object o : l) {
                            reserved.add(String.valueOf(o));
                        }
                    }
                    state.applyServerCommand(action, placeId, reserved);
                }
            }
        } catch (Exception e) {
            if (running) {
                System.err.println("[" + state.config().parkingId + "] Lecture TCP interrompue: " + e.getMessage());
            }
        }
    }

    private void closeSocket() {
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (Exception ignored) {
        }
    }
}
