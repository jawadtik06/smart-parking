package com.parking.agent;

import com.parking.common.Json;
import com.parking.common.Protocol;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Etat local du parking gere par l'agent: places simulees, places gerees par
 * le serveur (reservees ou occupees par une reservation) et indicateurs.
 * Toutes les mutations sont synchronisees pour garantir la coherence entre
 * le thread de simulation, le thread UDP et le thread TCP.
 */
public final class AgentState {

    private static final DateTimeFormatter TS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final AgentConfig config;
    private final List<String> placeIds = new ArrayList<>();
    /** Places occupees par la simulation de capteurs. */
    private final Set<String> simOccupied = ConcurrentHashMap.newKeySet();
    /** Places gerees par le serveur: placeId -> RESERVED | OCCUPIED. */
    private final Map<String, String> serverManaged = new ConcurrentHashMap<>();
    private final Random random = new Random();

    private volatile boolean communicationEnabled = true;
    private volatile boolean fullAnnounced = false;
    private volatile long lastMaintenanceSent = System.currentTimeMillis();

    public AgentState(AgentConfig config) {
        this.config = config;
        int initialOccupied = Math.max(0, (int) (config.totalPlaces * 0.4));
        for (int i = 1; i <= config.totalPlaces; i++) {
            placeIds.add(String.format("P%03d", i));
        }
        // Occupation initiale aleatoire
        List<String> shuffled = new ArrayList<>(placeIds);
        java.util.Collections.shuffle(shuffled, random);
        for (int i = 0; i < initialOccupied; i++) {
            simOccupied.add(shuffled.get(i));
        }
    }

    public AgentConfig config() {
        return config;
    }

    public List<String> placeIds() {
        return placeIds;
    }

    public boolean isCommunicationEnabled() {
        return communicationEnabled;
    }

    public void setCommunicationEnabled(boolean enabled) {
        this.communicationEnabled = enabled;
    }

    /** Un pas de simulation: arrivees et departs de vehicules sur les places non gerees. */
    public synchronized void simulateStep() {
        List<String> freeUnmanaged = new ArrayList<>();
        for (String id : placeIds) {
            if (!simOccupied.contains(id) && !serverManaged.containsKey(id)) {
                freeUnmanaged.add(id);
            }
        }
        List<String> occupiedSim = new ArrayList<>(simOccupied);

        if (!freeUnmanaged.isEmpty() && random.nextDouble() < config.arrivalProb) {
            String place = freeUnmanaged.get(random.nextInt(freeUnmanaged.size()));
            simOccupied.add(place);
            log("CAPTEUR: arrivee detectee sur " + place);
        }
        if (!occupiedSim.isEmpty() && random.nextDouble() < config.departureProb) {
            String place = occupiedSim.get(random.nextInt(occupiedSim.size()));
            simOccupied.remove(place);
            log("CAPTEUR: depart detecte sur " + place);
        }
    }

    /** Applique une commande du serveur sur une place (reserver, annuler, occuper, liberer). */
    public synchronized void applyServerCommand(String action, String placeId, List<String> reservedPlaces) {
        switch (action) {
            case Protocol.CMD_SYNC -> {
                serverManaged.clear();
                if (reservedPlaces != null) {
                    for (String p : reservedPlaces) {
                        serverManaged.put(p, Protocol.PLACE_RESERVED);
                    }
                }
                log("SYNC serveur: " + (reservedPlaces == null ? 0 : reservedPlaces.size()) + " place(s) reservee(s)");
            }
            case Protocol.CMD_RESERVE_PLACE -> {
                serverManaged.put(placeId, Protocol.PLACE_RESERVED);
                simOccupied.remove(placeId);
                log("COMMANDE: place " + placeId + " reservee par le serveur");
            }
            case Protocol.CMD_CANCEL_PLACE -> {
                serverManaged.remove(placeId);
                log("COMMANDE: reservation annulee pour " + placeId);
            }
            case Protocol.CMD_OCCUPY_PLACE -> {
                serverManaged.put(placeId, Protocol.PLACE_OCCUPIED);
                simOccupied.remove(placeId);
                log("COMMANDE: vehicule arrive sur " + placeId);
            }
            case Protocol.CMD_FREE_PLACE -> {
                serverManaged.remove(placeId);
                log("COMMANDE: place " + placeId + " liberee");
            }
            default -> log("COMMANDE inconnue: " + action);
        }
    }

    /** Liste des identifiants de places actuellement occupees (simulation + reservations arrivees). */
    public synchronized List<String> occupiedIds() {
        List<String> ids = new ArrayList<>(simOccupied);
        for (Map.Entry<String, String> e : serverManaged.entrySet()) {
            if (Protocol.PLACE_OCCUPIED.equals(e.getValue())) {
                ids.add(e.getKey());
            }
        }
        ids.sort(String::compareTo);
        return ids;
    }

    public synchronized int occupiedCount() {
        int managedOccupied = 0;
        for (String v : serverManaged.values()) {
            if (Protocol.PLACE_OCCUPIED.equals(v)) {
                managedOccupied++;
            }
        }
        return simOccupied.size() + managedOccupied;
    }

    public synchronized int reservedCount() {
        int n = 0;
        for (String v : serverManaged.values()) {
            if (Protocol.PLACE_RESERVED.equals(v)) {
                n++;
            }
        }
        return n;
    }

    public synchronized int availableCount() {
        return config.totalPlaces - occupiedCount() - reservedCount();
    }

    /** Construit la trame JSON d'etat transmise en UDP. */
    public synchronized String buildStateJson() {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("type", Protocol.MSG_STATE);
        state.put("parkingId", config.parkingId);
        state.put("totalPlaces", config.totalPlaces);
        state.put("occupiedPlaces", occupiedCount());
        state.put("availablePlaces", availableCount());
        state.put("reservedPlaces", reservedCount());
        state.put("occupiedIds", occupiedIds());
        state.put("timestamp", LocalDateTime.now().format(TS));
        return Json.write(state);
    }

    /** Determine si un evenement TCP doit etre emis apres ce pas de simulation. */
    public synchronized String pollEvent() {
        int occupiedOrReserved = occupiedCount() + reservedCount();
        if (occupiedOrReserved >= config.totalPlaces) {
            if (!fullAnnounced) {
                fullAnnounced = true;
                return Protocol.EVT_FULL;
            }
        } else if (fullAnnounced) {
            fullAnnounced = false;
            return Protocol.EVT_AVAILABLE;
        }
        if (random.nextDouble() < config.anomalyProb) {
            String place = placeIds.get(random.nextInt(placeIds.size()));
            lastAnomalyPlace = place;
            return Protocol.EVT_ANOMALY;
        }
        if (config.maintenanceEveryMs > 0
                && System.currentTimeMillis() - lastMaintenanceSent >= config.maintenanceEveryMs) {
            lastMaintenanceSent = System.currentTimeMillis();
            return Protocol.EVT_MAINTENANCE;
        }
        return null;
    }

    private volatile String lastAnomalyPlace;

    public String lastAnomalyPlace() {
        return lastAnomalyPlace == null ? placeIds.get(0) : lastAnomalyPlace;
    }

    public void noteMaintenanceSent() {
        lastMaintenanceSent = System.currentTimeMillis();
    }

    private void log(String message) {
        System.out.printf("[%s] [%s] %s%n", LocalDateTime.now().format(TS), config.parkingId, message);
    }
}
