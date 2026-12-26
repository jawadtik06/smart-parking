package com.parking.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Aides de test: fichiers de configuration et d'utilisateurs temporaires. */
final class TestSupport {

    private TestSupport() {
    }

    /** Configuration serveur minimale pointant l'historique vers un repertoire temporaire. */
    static ServerConfig serverConfig(Path tempDir, long inactivityTimeoutMs, double threshold)
            throws IOException {
        Path cfg = Files.createTempFile(tempDir, "server-", ".properties");
        Properties p = new Properties();
        p.setProperty("server.udp.port", "0");
        p.setProperty("server.tcp.port", "0");
        p.setProperty("server.rmi.port", "0");
        p.setProperty("server.inactivity.timeout.ms", String.valueOf(inactivityTimeoutMs));
        p.setProperty("server.monitor.interval.ms", "50");
        p.setProperty("server.alert.occupancy.threshold", String.valueOf(threshold));
        p.setProperty("server.history.file",
                Files.createTempFile(tempDir, "history-", ".log").toString());
        p.setProperty("server.users.file", usersFile(tempDir));
        try (var out = Files.newOutputStream(cfg)) {
            p.store(out, "tests");
        }
        return ServerConfig.load(cfg.toString());
    }

    /** Fichier users.properties equivalent a la configuration de demonstration. */
    static String usersFile(Path tempDir) throws IOException {
        Path users = Files.createTempFile(tempDir, "users-", ".properties");
        String content = "admin=" + UserStore.sha256("admin123") + ":ADMIN\n"
                + "user1=" + UserStore.sha256("user123") + ":USER\n";
        Files.writeString(users, content);
        return users.toString();
    }
}
