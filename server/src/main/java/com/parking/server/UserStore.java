package com.parking.server;

import com.parking.common.ParkingServiceException;
import com.parking.common.dto.UserInfo;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gestion des utilisateurs: comptes definis dans users.properties
 * (user=sha256(motdepasse):ROLE), jetons de session RMI.
 */
public final class UserStore {

    private final Map<String, String[]> users = new ConcurrentHashMap<>();      // username -> [hash, role]
    private final Map<String, String> tokens = new ConcurrentHashMap<>();      // token -> username

    public UserStore(String usersFile) throws IOException {
        Properties p = new Properties();
        Path file = Path.of(usersFile);
        try (InputStream in = Files.exists(file) ? new FileInputStream(file.toFile())
                : UserStore.class.getResourceAsStream("/" + usersFile)) {
            if (in == null) {
                throw new IOException("Fichier utilisateurs introuvable: " + usersFile);
            }
            p.load(in);
        }
        for (String name : p.stringPropertyNames()) {
            String value = p.getProperty(name, "");
            String[] parts = value.split(":");
            if (parts.length == 2) {
                users.put(name.trim(), new String[]{parts[0].trim().toLowerCase(), parts[1].trim().toUpperCase()});
            }
        }
    }

    public UserInfo login(String username, String password) throws ParkingServiceException {
        // ConcurrentHashMap refuse les cles nulles: sans ce controle, un appel
        // RMI avec un identifiant absent levait une NullPointerException au
        // lieu d'un refus metier propre.
        if (username == null || password == null || username.isBlank() || password.isBlank()) {
            throw new ParkingServiceException("Identifiants invalides.");
        }
        String[] creds = users.get(username);
        if (creds == null || !creds[0].equals(sha256(password))) {
            throw new ParkingServiceException("Identifiants invalides.");
        }
        String token = UUID.randomUUID().toString();
        tokens.put(token, username);
        return new UserInfo(token, username, creds[1]);
    }

    public String requireValidToken(String token) throws ParkingServiceException {
        if (token == null || token.isBlank()) {
            throw new ParkingServiceException("Session invalide ou expiree.");
        }
        String username = tokens.get(token);
        if (username == null) {
            throw new ParkingServiceException("Session invalide ou expiree.");
        }
        return username;
    }

    public String requireAdmin(String token) throws ParkingServiceException {
        String username = requireValidToken(token);
        String[] creds = users.get(username);
        if (creds == null || !UserInfo.ROLE_ADMIN.equals(creds[1])) {
            throw new ParkingServiceException("Operation reservee a l'administrateur.");
        }
        return username;
    }

    public String roleOf(String username) {
        String[] creds = users.get(username);
        return creds == null ? UserInfo.ROLE_USER : creds[1];
    }

    static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
