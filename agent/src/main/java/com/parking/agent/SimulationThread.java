package com.parking.agent;

import com.parking.common.Json;
import com.parking.common.Protocol;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;

/**
 * Thread de simulation des capteurs: fait evoluer l'occupation du parking
 * et pousse les evenements importants vers la file TCP.
 */
public final class SimulationThread extends Thread {

    private final AgentState state;
    private final BlockingQueue<String> eventQueue;
    private volatile boolean running = true;

    public SimulationThread(AgentState state, BlockingQueue<String> eventQueue) {
        super("sim-" + state.config().parkingId);
        setDaemon(true);
        this.state = state;
        this.eventQueue = eventQueue;
    }

    public void shutdown() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        while (running) {
            try {
                state.simulateStep();
                String event = state.pollEvent();
                if (event != null) {
                    eventQueue.put(buildEventJson(event));
                    if (Protocol.EVT_MAINTENANCE.equals(event)) {
                        state.noteMaintenanceSent();
                    }
                }
                Thread.sleep(state.config().simTickMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                System.err.println("Erreur simulation: " + e.getMessage());
            }
        }
    }

    private String buildEventJson(String eventType) {
        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("type", Protocol.MSG_EVENT);
        ev.put("parkingId", state.config().parkingId);
        ev.put("eventType", eventType);
        ev.put("message", describe(eventType));
        ev.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        return Json.write(ev);
    }

    private String describe(String eventType) {
        return switch (eventType) {
            case Protocol.EVT_FULL -> "Occupation complete du parking";
            case Protocol.EVT_AVAILABLE -> "Liberation: une place est de nouveau disponible";
            case Protocol.EVT_ANOMALY -> "Anomalie capteur sur la place " + state.lastAnomalyPlace();
            case Protocol.EVT_MAINTENANCE -> "Evenement configure: maintenance planifiee";
            default -> eventType;
        };
    }
}
