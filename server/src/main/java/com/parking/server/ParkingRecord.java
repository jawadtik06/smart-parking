package com.parking.server;

import com.parking.common.Protocol;

import java.io.PrintWriter;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Etat consolide d'un parking cote serveur. Les acces concurrents (thread UDP,
 * threads TCP, moniteur d'inactivite, appels RMI) sont proteges en
 * synchronisant sur l'instance de l'enregistrement.
 */
public final class ParkingRecord {

    private static final DateTimeFormatter TS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    public final String parkingId;
    public volatile String name;
    public volatile String city;
    public final int totalPlaces;

    /** Places occupees d'apres le dernier etat UDP de l'agent. */
    final Set<String> occupiedFromAgent = new HashSet<>();
    /** Places gerees par les reservations: placeId -> RESERVED | OCCUPIED. */
    final Map<String, String> managed = new HashMap<>();
    /** Reservations vivantes de ce parking: id -> Reservation. */
    final Map<String, Reservation> reservations = new LinkedHashMap<>();

    volatile long lastSeenMs = 0;
    volatile boolean online = false;
    volatile PrintWriter agentLink; // canal TCP vers l'agent (peut etre null)

    volatile boolean thresholdAlertActive = false;
    volatile boolean fullAlertActive = false;

    ParkingRecord(String parkingId, String name, String city, int totalPlaces) {
        this.parkingId = parkingId;
        this.name = name;
        this.city = city;
        this.totalPlaces = totalPlaces;
    }

    // ----- methodes appelees sous verrou (synchronized sur this) -----

    int occupiedCount() {
        Set<String> union = new HashSet<>(occupiedFromAgent);
        for (Map.Entry<String, String> e : managed.entrySet()) {
            if (Protocol.PLACE_OCCUPIED.equals(e.getValue())) {
                union.add(e.getKey());
            }
        }
        return union.size();
    }

    int reservedCount() {
        int n = 0;
        for (String v : managed.values()) {
            if (Protocol.PLACE_RESERVED.equals(v)) {
                n++;
            }
        }
        return n;
    }

    int availableCount() {
        return totalPlaces - occupiedCount() - reservedCount();
    }

    double occupancyRate() {
        return totalPlaces == 0 ? 0 : (double) occupiedCount() / totalPlaces;
    }

    String lastSeenIso() {
        return lastSeenMs == 0 ? "-" : LocalDateTime.ofInstant(
                Instant.ofEpochMilli(lastSeenMs), ZoneId.systemDefault()).format(TS);
    }

    List<String> placeIds() {
        List<String> ids = new ArrayList<>(totalPlaces);
        for (int i = 1; i <= totalPlaces; i++) {
            ids.add(String.format("P%03d", i));
        }
        return ids;
    }
}
