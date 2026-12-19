package com.parking.server;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Configuration du serveur central, chargee depuis server.properties. */
public final class ServerConfig {

    public final int udpPort;
    public final int tcpPort;
    public final int rmiPort;
    public final long inactivityTimeoutMs;
    public final long monitorIntervalMs;
    public final double occupancyAlertThreshold;
    public final String historyFile;
    public final String usersFile;

    private ServerConfig(Properties p) {
        this.udpPort = intOf(p, "server.udp.port", 6000);
        this.tcpPort = intOf(p, "server.tcp.port", 6001);
        this.rmiPort = intOf(p, "server.rmi.port", 1099);
        this.inactivityTimeoutMs = longOf(p, "server.inactivity.timeout.ms", 20000);
        this.monitorIntervalMs = longOf(p, "server.monitor.interval.ms", 5000);
        this.occupancyAlertThreshold = doubleOf(p, "server.alert.occupancy.threshold", 0.8);
        this.historyFile = p.getProperty("server.history.file", "logs/history.log");
        this.usersFile = p.getProperty("server.users.file", "config/users.properties");
    }

    public static ServerConfig load(String path) throws IOException {
        Properties p = new Properties();
        Path file = Path.of(path);
        try (InputStream in = Files.exists(file) ? new FileInputStream(file.toFile())
                : ServerConfig.class.getResourceAsStream("/" + path)) {
            if (in == null) {
                throw new IOException("Fichier de configuration introuvable: " + path);
            }
            p.load(in);
        }
        return new ServerConfig(p);
    }

    private static int intOf(Properties p, String k, int def) {
        String v = p.getProperty(k);
        return v == null ? def : Integer.parseInt(v.trim());
    }

    private static long longOf(Properties p, String k, long def) {
        String v = p.getProperty(k);
        return v == null ? def : Long.parseLong(v.trim());
    }

    private static double doubleOf(Properties p, String k, double def) {
        String v = p.getProperty(k);
        return v == null ? def : Double.parseDouble(v.trim());
    }
}
