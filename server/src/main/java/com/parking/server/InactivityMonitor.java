package com.parking.server;

/** Thread de surveillance: detecte les agents qui ne transmettent plus de donnees. */
public final class InactivityMonitor extends Thread {

    private final ParkingRegistry registry;
    private final long intervalMs;
    private volatile boolean running = true;

    public InactivityMonitor(ParkingRegistry registry, long intervalMs) {
        super("inactivity-monitor");
        this.registry = registry;
        this.intervalMs = intervalMs;
    }

    public void shutdown() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(intervalMs);
                registry.detectInactiveAgents();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                System.err.println("Erreur moniteur d'inactivite: " + e.getMessage());
            }
        }
    }
}
