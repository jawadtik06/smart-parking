package com.parking.server;

import java.net.ServerSocket;
import java.net.Socket;

/**
 * Thread d'acceptation TCP: chaque agent connecte obtient son propre thread
 * de traitement (gestion concurrente de plusieurs agents).
 */
public final class TcpAcceptorThread extends Thread {

    private final ParkingRegistry registry;
    private final int port;
    private volatile boolean running = true;

    public TcpAcceptorThread(ParkingRegistry registry, int port) {
        super("tcp-acceptor");
        this.registry = registry;
        this.port = port;
    }

    public void shutdown() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("Serveur TCP en ecoute sur le port " + port);
            while (running) {
                Socket client = serverSocket.accept();
                Thread handler = new Thread(new TcpAgentHandler(registry, client),
                        "tcp-agent-" + client.getRemoteSocketAddress());
                handler.setDaemon(true);
                handler.start();
            }
        } catch (Exception e) {
            if (running) {
                System.err.println("Serveur TCP interrompu: " + e.getMessage());
            }
        }
    }
}
