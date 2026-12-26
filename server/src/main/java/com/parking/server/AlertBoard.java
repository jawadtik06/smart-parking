package com.parking.server;

import com.parking.common.dto.AlertDto;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/** Tableau des alertes: seuil d'occupation, parking complet, agent indisponible, anomalie. */
public final class AlertBoard {

    private static final DateTimeFormatter TS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final int MAX_ALERTS = 300;
    private static final long ANOMALY_TTL_MS = 60000;

    private final Deque<AlertDto> alerts = new ArrayDeque<>();

    public synchronized void raise(String type, String parkingId, String message) {
        // Correctif documente: ne pas empiler une deuxieme alerte active du meme
        // type pour un meme parking (l'evenement TCP FULL et l'evaluation de
        // l'etat produisaient deux alertes PARKING_FULL, dont une seule etait
        // fermee par resolve()). Les comparaisons sont sures pour les champs
        // absents (alertes informatives sans type ni parking).
        for (AlertDto a : alerts) {
            if (a.isActive() && java.util.Objects.equals(a.getAlertType(), type)
                    && java.util.Objects.equals(a.getParkingId(), parkingId)) {
                return;
            }
        }
        add(type, parkingId, message, true);
    }

    public synchronized void add(String type, String parkingId, String message, boolean active) {
        alerts.addLast(new AlertDto(LocalDateTime.now().format(TS), type, parkingId, message, active));
        while (alerts.size() > MAX_ALERTS) {
            alerts.removeFirst();
        }
    }

    public synchronized void resolve(String type, String parkingId) {
        Iterator<AlertDto> it = alerts.descendingIterator();
        while (it.hasNext()) {
            AlertDto a = it.next();
            if (java.util.Objects.equals(a.getAlertType(), type)
                    && java.util.Objects.equals(a.getParkingId(), parkingId) && a.isActive()) {
                a.setActive(false);
                return;
            }
        }
    }

    /** Alertes actives (les anomalies expirent apres 60 s). */
    public synchronized List<AlertDto> activeAlerts() {
        long now = System.currentTimeMillis();
        List<AlertDto> out = new ArrayList<>();
        for (AlertDto a : alerts) {
            if (!a.isActive()) {
                continue;
            }
            if ("ANOMALY".equals(a.getAlertType())) {
                if (now - toEpoch(a.getTimestamp()) > ANOMALY_TTL_MS) {
                    a.setActive(false);
                    continue;
                }
            }
            out.add(a);
        }
        return out;
    }

    public synchronized List<AlertDto> recent(int limit) {
        List<AlertDto> out = new ArrayList<>();
        Iterator<AlertDto> it = alerts.descendingIterator();
        while (it.hasNext() && out.size() < limit) {
            out.add(it.next());
        }
        return out;
    }

    private static long toEpoch(String iso) {
        try {
            return LocalDateTime.parse(iso, TS).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (Exception e) {
            return System.currentTimeMillis();
        }
    }
}
