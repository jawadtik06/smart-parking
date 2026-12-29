package com.parking.server;

import com.parking.common.Json;
import com.parking.common.ParkingServiceException;
import com.parking.common.Protocol;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;

import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Coeur metier du serveur central: registre des parkings, model des places,
 * reservations protegees contre les doubles reservations concurrentes,
 * alertes, historique et statistiques.
 */
public final class ParkingRegistry {

    private static final DateTimeFormatter TS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final ServerConfig config;
    private final Map<String, ParkingRecord> parkings = new ConcurrentHashMap<>();
    private final Map<String, Reservation> reservationsById = new ConcurrentHashMap<>();
    private final AtomicLong reservationSeq = new AtomicLong();
    private final HistoryLog history;
    private final AlertBoard alerts;

    public ParkingRegistry(ServerConfig config) {
        this.config = config;
        this.history = new HistoryLog(config.historyFile);
        this.alerts = new AlertBoard();
    }

    public HistoryLog history() {
        return history;
    }

    public AlertBoard alerts() {
        return alerts;
    }

    // ------------------------------------------------------------------
    // Enregistrement et mise a jour de l'etat des agents
    // ------------------------------------------------------------------

    /** Enregistre (ou met a jour) un agent qui vient de s'identifier via TCP. */
    public void registerAgent(String parkingId, String name, String city, int totalPlaces, PrintWriter link) {
        ParkingRecord rec = parkings.computeIfAbsent(parkingId,
                id -> new ParkingRecord(id, name, city, totalPlaces));
        synchronized (rec) {
            rec.name = name;
            rec.city = city;
            rec.agentLink = link;
            rec.online = true;
            rec.lastSeenMs = System.currentTimeMillis();
            rec.occupiedFromAgent.clear();
            rec.occupiedFromAgent.addAll(initialOccupancy(totalPlaces));
            sendSyncCommand(rec);
        }
        alerts.resolve("AGENT_OFFLINE", parkingId);
        history.add("REGISTER", parkingId, "SYSTEM",
                "Agent enregistre (" + name + ", " + city + ", " + totalPlaces + " places)");
        // tracee comme evenement informatif dans le tableau des alertes
        alerts.add("AGENT_ONLINE", parkingId, "Agent du parking " + name + " en ligne", false);
    }

    private static List<String> initialOccupancy(int totalPlaces) {
        List<String> occupied = new ArrayList<>();
        int initial = Math.max(1, (int) (totalPlaces * 0.4));
        for (int i = 1; i <= initial; i++) {
            occupied.add(String.format("P%03d", i));
        }
        return occupied;
    }

    /** Applique un etat periodique recu en UDP (ou un message BYE). */
    public void applyAgentMessage(Map<String, Object> msg) {
        String parkingId = Json.getString(msg, "parkingId", null);
        if (parkingId == null) {
            return;
        }
        ParkingRecord rec = parkings.get(parkingId);
        if (rec == null) {
            history.add("UNKNOWN_AGENT", parkingId, "SYSTEM", "Etat recu d'un parking non enregistre (ignore)");
            return;
        }
        if ("BYE".equals(Json.getString(msg, "type", ""))) {
            markOffline(rec, "arret declare par l'agent");
            return;
        }
        Object rawIds = msg.get("occupiedIds");
        List<String> occupiedIds = new ArrayList<>();
        if (rawIds instanceof List<?> l) {
            for (Object o : l) {
                occupiedIds.add(String.valueOf(o));
            }
        }
        synchronized (rec) {
            rec.occupiedFromAgent.clear();
            rec.occupiedFromAgent.addAll(occupiedIds);
            evaluateAlerts(rec);
            markOnlineLocked(rec);
        }
    }

    /** Traite un evenement important recu via TCP. */
    public void applyAgentEvent(Map<String, Object> msg, PrintWriter link) {
        String parkingId = Json.getString(msg, "parkingId", null);
        String eventType = Json.getString(msg, "eventType", "UNKNOWN");
        String message = Json.getString(msg, "message", "");
        ParkingRecord rec = parkingId == null ? null : parkings.get(parkingId);
        if (rec == null) {
            history.add("UNKNOWN_AGENT", String.valueOf(parkingId), "SYSTEM", "Evenement d'un agent inconnu (ignore)");
            return;
        }
        synchronized (rec) {
            rec.agentLink = link;
            markOnlineLocked(rec);
            switch (eventType) {
                case Protocol.EVT_FULL -> {
                    rec.fullAlertActive = true;
                    alerts.raise("PARKING_FULL", parkingId, "Parking complet: " + message);
                }
                case Protocol.EVT_AVAILABLE -> {
                    alerts.resolve("PARKING_FULL", parkingId);
                    rec.fullAlertActive = false;
                }
                case Protocol.EVT_ANOMALY -> alerts.raise("ANOMALY", parkingId, "Anomalie: " + message);
                default -> {
                }
            }
        }
        history.add("EVENT_" + eventType, parkingId, "AGENT", message);
    }

    // ------------------------------------------------------------------
    // Reservations (sections critiques protegees contre la concurrence)
    // ------------------------------------------------------------------

    /** Reserve une place; placeId nul => premiere place libre. */
    public ReservationDto reserve(String username, String parkingId, String placeId)
            throws ParkingServiceException {
        ParkingRecord rec = requireParking(parkingId);
        synchronized (rec) {
            if (!rec.online) {
                throw new ParkingServiceException(
                        "Parking " + parkingId + " indisponible: agent hors ligne");
            }
            String target = placeId;
            if (target == null) {
                target = firstFreePlace(rec);
                if (target == null) {
                    throw new ParkingServiceException("Aucune place disponible dans " + parkingId);
                }
            }
            if (!rec.placeIds().contains(target)) {
                throw new ParkingServiceException("Place inconnue: " + target);
            }
            if (!isFree(rec, target)) {
                throw new ParkingServiceException("Place " + target + " deja reservee ou occupee");
            }
            Reservation r = new Reservation("R" + reservationSeq.incrementAndGet(),
                    parkingId, target, username, LocalDateTime.now().format(TS));
            rec.managed.put(target, Protocol.PLACE_RESERVED);
            rec.reservations.put(r.id, r);
            reservationsById.put(r.id, r);
            sendCommand(rec, Protocol.CMD_RESERVE_PLACE, target);
            history.add("RESERVATION", parkingId, username, "Reservation de la place " + target + " (" + r.id + ")");
            evaluateAlerts(rec);
            return toDto(r);
        }
    }

    /**
     * Annule une reservation active. Seul le proprietaire de la reservation ou
     * un administrateur peut l'annuler (controle documente au chapitre Bilan).
     */
    public void cancelReservation(String username, boolean admin, String reservationId)
            throws ParkingServiceException {
        Reservation r = requireReservation(reservationId);
        ParkingRecord rec = requireParking(r.parkingId);
        synchronized (rec) {
            requireOwner(r, username, admin);
            if (!Reservation.STATUS_ACTIVE.equals(r.status)) {
                throw new ParkingServiceException("Seule une reservation active peut etre annulee (" + r.status + ")");
            }
            r.status = Reservation.STATUS_CANCELLED;
            rec.managed.remove(r.placeId);
            sendCommand(rec, Protocol.CMD_CANCEL_PLACE, r.placeId);
            history.add("CANCELLATION", r.parkingId, username, "Annulation de " + r.id + " (place " + r.placeId + ")");
        }
    }

    /** Confirme l'arrivee du vehicule; proprietaire ou administrateur uniquement. */
    public void confirmArrival(String username, boolean admin, String reservationId)
            throws ParkingServiceException {
        Reservation r = requireReservation(reservationId);
        ParkingRecord rec = requireParking(r.parkingId);
        synchronized (rec) {
            requireOwner(r, username, admin);
            if (!Reservation.STATUS_ACTIVE.equals(r.status)) {
                throw new ParkingServiceException("Reservation " + r.id + " non active (" + r.status + ")");
            }
            r.status = Reservation.STATUS_IN_USE;
            rec.managed.put(r.placeId, Protocol.PLACE_OCCUPIED);
            sendCommand(rec, Protocol.CMD_OCCUPY_PLACE, r.placeId);
            history.add("ARRIVAL", r.parkingId, username, "Arrivee confirmee: place " + r.placeId + " occupee");
            evaluateAlerts(rec);
        }
    }

    /** Libere la place au depart du vehicule; proprietaire ou administrateur uniquement. */
    public void releasePlace(String username, boolean admin, String reservationId)
            throws ParkingServiceException {
        Reservation r = requireReservation(reservationId);
        ParkingRecord rec = requireParking(r.parkingId);
        synchronized (rec) {
            requireOwner(r, username, admin);
            if (!Reservation.STATUS_IN_USE.equals(r.status)) {
                throw new ParkingServiceException("La place ne peut etre liberee qu'apres l'arrivee (" + r.status + ")");
            }
            r.status = Reservation.STATUS_COMPLETED;
            rec.managed.remove(r.placeId);
            sendCommand(rec, Protocol.CMD_FREE_PLACE, r.placeId);
            history.add("DEPARTURE", r.parkingId, username, "Place " + r.placeId + " liberee, reservation terminee");
            evaluateAlerts(rec);
        }
    }

    /**
     * Refuse l'operation si l'appelant n'est ni le proprietaire de la
     * reservation ni un administrateur (corrige le defaut ou user1 pouvait
     * annuler une reservation d'admin par RMI).
     */
    private static void requireOwner(Reservation r, String username, boolean admin)
            throws ParkingServiceException {
        if (!admin && !r.username.equals(username)) {
            throw new ParkingServiceException("Cette reservation ne vous appartient pas.");
        }
    }

    public List<ReservationDto> reservationDtos(String username, boolean admin) {
        List<ReservationDto> out = new ArrayList<>();
        for (Reservation r : new TreeMap<>(reservationsById).values()) {
            if (admin || r.username.equals(username)) {
                out.add(toDto(r));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Consultation, recherche, statistiques, alertes
    // ------------------------------------------------------------------

    public List<ParkingStatusDto> parkingDtos() {
        List<ParkingStatusDto> out = new ArrayList<>();
        for (ParkingRecord rec : new TreeMap<>(parkings).values()) {
            out.add(snapshot(rec));
        }
        return out;
    }

    public ParkingStatusDto parkingDto(String parkingId) throws ParkingServiceException {
        ParkingRecord rec = requireParking(parkingId);
        return snapshot(rec);
    }

    public List<ParkingStatusDto> search(String query, String city, boolean onlyAvailable) {
        List<ParkingStatusDto> out = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String c = city == null ? "" : city.trim().toLowerCase(Locale.ROOT);
        for (ParkingStatusDto dto : parkingDtos()) {
            boolean match = q.isEmpty()
                    || dto.getParkingId().toLowerCase(Locale.ROOT).contains(q)
                    || dto.getName().toLowerCase(Locale.ROOT).contains(q);
            if (!c.isEmpty()) {
                match = match && dto.getCity().toLowerCase(Locale.ROOT).contains(c);
            }
            if (onlyAvailable) {
                match = match && dto.getAvailablePlaces() > 0;
            }
            if (match) {
                out.add(dto);
            }
        }
        return out;
    }

    public String statisticsCsv() {
        StringBuilder sb = new StringBuilder("parkingId;name;city;total;occupied;reserved;available;rate;status\r\n");
        for (ParkingStatusDto d : parkingDtos()) {
            sb.append(d.getParkingId()).append(';').append(d.getName()).append(';').append(d.getCity()).append(';')
                    .append(d.getTotalPlaces()).append(';').append(d.getOccupiedPlaces()).append(';')
                    .append(d.getReservedPlaces()).append(';').append(d.getAvailablePlaces()).append(';')
                    .append(String.format(Locale.ROOT, "%.2f", d.getOccupancyRate())).append(';')
                    .append(d.getAgentStatus()).append("\r\n");
        }
        return sb.toString();
    }

    public List<AlertDto> activeAlerts() {
        return alerts.activeAlerts();
    }

    public List<HistoryEntryDto> recentHistory(int limit) {
        return history.recent(limit <= 0 ? 200 : limit);
    }

    public String historyCsv() {
        return history.toCsv();
    }

    // ------------------------------------------------------------------
    // Detection des agents inactifs
    // ------------------------------------------------------------------

    /** Appele periodiquement par le moniteur d'inactivite. */
    public void detectInactiveAgents() {
        long now = System.currentTimeMillis();
        for (ParkingRecord rec : parkings.values()) {
            synchronized (rec) {
                if (rec.online && now - rec.lastSeenMs > config.inactivityTimeoutMs) {
                    markOfflineLocked(rec, "aucun message depuis plus de "
                            + (config.inactivityTimeoutMs / 1000) + " s");
                }
            }
        }
    }

    /** Tout message recu (UDP ou TCP) prouve que l'agent est joignable. Appele sous verrou sur rec. */
    private void markOnlineLocked(ParkingRecord rec) {
        boolean wasOffline = !rec.online;
        rec.online = true;
        rec.lastSeenMs = System.currentTimeMillis();
        if (wasOffline) {
            alerts.resolve("AGENT_OFFLINE", rec.parkingId);
            alerts.add("AGENT_ONLINE", rec.parkingId,
                    "Agent du parking " + rec.name + " de nouveau en ligne", false);
            history.add("AGENT_ONLINE", rec.parkingId, "SYSTEM", "Communication retablie avec l'agent");
        }
    }

    private void markOffline(ParkingRecord rec, String reason) {
        synchronized (rec) {
            markOfflineLocked(rec, reason);
        }
    }

    private void markOfflineLocked(ParkingRecord rec, String reason) {
        rec.online = false;
        alerts.raise("AGENT_OFFLINE", rec.parkingId,
                "Agent " + rec.parkingId + " indisponible (" + reason + ")");
        history.add("AGENT_OFFLINE", rec.parkingId, "SYSTEM", "Agent inactif: " + reason);
    }

    // ------------------------------------------------------------------
    // Internes
    // ------------------------------------------------------------------

    private ParkingStatusDto snapshot(ParkingRecord rec) {
        synchronized (rec) {
            int occupied = rec.occupiedCount();
            int reserved = rec.reservedCount();
            return new ParkingStatusDto(
                    rec.parkingId, rec.name, rec.city, rec.totalPlaces, occupied, reserved,
                    rec.totalPlaces - occupied - reserved,
                    rec.totalPlaces == 0 ? 0 : (double) occupied / rec.totalPlaces,
                    rec.online ? Protocol.AGENT_ONLINE : Protocol.AGENT_OFFLINE,
                    rec.lastSeenIso(), rec.lastSeenMs);
        }
    }

    private ParkingRecord requireParking(String parkingId) throws ParkingServiceException {
        ParkingRecord rec = parkingId == null ? null : parkings.get(parkingId);
        if (rec == null) {
            throw new ParkingServiceException("Parking inconnu: " + parkingId);
        }
        return rec;
    }

    private Reservation requireReservation(String reservationId) throws ParkingServiceException {
        Reservation r = reservationId == null ? null : reservationsById.get(reservationId);
        if (r == null) {
            throw new ParkingServiceException("Reservation inconnue: " + reservationId);
        }
        return r;
    }

    private static boolean isFree(ParkingRecord rec, String placeId) {
        return !rec.occupiedFromAgent.contains(placeId)
                && !rec.managed.containsKey(placeId);
    }

    private static String firstFreePlace(ParkingRecord rec) {
        for (String id : rec.placeIds()) {
            if (isFree(rec, id)) {
                return id;
            }
        }
        return null;
    }

    private void evaluateAlerts(ParkingRecord rec) {
        // appele sous verrou sur rec
        double rate = rec.occupancyRate();
        if (rate >= config.occupancyAlertThreshold) {
            if (!rec.thresholdAlertActive) {
                rec.thresholdAlertActive = true;
                alerts.raise("OCCUPANCY_THRESHOLD", rec.parkingId,
                        String.format(Locale.ROOT, "Taux d'occupation %.0f%% >= seuil %.0f%%",
                                rate * 100, config.occupancyAlertThreshold * 100));
                history.add("ALERT", rec.parkingId, "SYSTEM", "Seuil d'occupation depasse");
            }
        } else if (rec.thresholdAlertActive) {
            rec.thresholdAlertActive = false;
            alerts.resolve("OCCUPANCY_THRESHOLD", rec.parkingId);
            history.add("ALERT_RESOLVED", rec.parkingId, "SYSTEM", "Taux d'occupation repasse sous le seuil");
        }
        int occupiedOrReserved = rec.occupiedCount() + rec.reservedCount();
        if (occupiedOrReserved >= rec.totalPlaces) {
            if (!rec.fullAlertActive) {
                rec.fullAlertActive = true;
                alerts.raise("PARKING_FULL", rec.parkingId, "Parking complet: aucune place disponible");
                history.add("ALERT", rec.parkingId, "SYSTEM", "Parking complet");
            }
        } else if (rec.fullAlertActive) {
            rec.fullAlertActive = false;
            alerts.resolve("PARKING_FULL", rec.parkingId);
            history.add("ALERT_RESOLVED", rec.parkingId, "SYSTEM", "Une place est de nouveau disponible");
        }
    }

    private void sendCommand(ParkingRecord rec, String action, String placeId) {
        Map<String, Object> cmd = new LinkedHashMap<>();
        cmd.put("type", "CMD");
        cmd.put("action", action);
        cmd.put("placeId", placeId);
        writeLine(rec, Json.write(cmd));
    }

    private void sendSyncCommand(ParkingRecord rec) {
        Map<String, Object> cmd = new LinkedHashMap<>();
        cmd.put("type", "CMD");
        cmd.put("action", Protocol.CMD_SYNC);
        cmd.put("reservedPlaces", rec.managed.keySet());
        writeLine(rec, Json.write(cmd));
    }

    private void writeLine(ParkingRecord rec, String line) {
        PrintWriter link = rec.agentLink;
        if (link != null) {
            try {
                link.println(line);
            } catch (Exception ignored) {
                // agent momentanement deconnecte: le SYNC a la reconnexion resynchronise
            }
        }
    }

    private static ReservationDto toDto(Reservation r) {
        return new ReservationDto(r.id, r.parkingId, r.placeId, r.username, r.createdAt, r.status);
    }
}
