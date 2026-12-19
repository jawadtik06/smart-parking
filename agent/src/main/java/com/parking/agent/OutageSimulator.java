package com.parking.agent;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Simule une interruption temporaire de communication afin de tester la
 * detection des agents indisponibles cote serveur.
 */
public final class OutageSimulator extends Thread {

    private final AgentState state;
    private volatile boolean running = true;

    public OutageSimulator(AgentState state) {
        super("outage-" + state.config().parkingId);
        setDaemon(true);
        this.state = state;
    }

    public void shutdown() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(state.config().outageEveryMs);
                if (!running) {
                    return;
                }
                state.setCommunicationEnabled(false);
                System.out.println("[" + LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                        + "] [" + state.config().parkingId + "] COUPURE SIMULEE pendant "
                        + state.config().outageDurationMs + " ms");
                Thread.sleep(state.config().outageDurationMs);
                state.setCommunicationEnabled(true);
                System.out.println("[" + state.config().parkingId + "] Communication retablie");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                state.setCommunicationEnabled(true);
                return;
            }
        }
    }
}
