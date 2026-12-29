package com.parking.client.model;

import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;

import javax.swing.SwingUtilities;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modele MVC cote client: cache local des donnees distantes, notifie les vues.
 * Les notifications sont toujours remises au thread EDT: les vues Swing ne sont
 * donc jamais modifiees depuis un thread de travail RMI.
 */
public final class ClientModel {

    public interface Listener {
        void modelUpdated();
    }

    private final List<Listener> listeners = new ArrayList<>();

    private volatile UserInfo userInfo;
    private volatile List<ParkingStatusDto> parkings = new ArrayList<>();
    private volatile List<ReservationDto> reservations = new ArrayList<>();
    private volatile List<HistoryEntryDto> history = new ArrayList<>();
    private volatile List<AlertDto> alerts = new ArrayList<>();
    /** Noms de tous les parkings deja vus: un filtre actif n'en masque pas le libelle ailleurs. */
    private final Map<String, String> parkingNames = new ConcurrentHashMap<>();
    private volatile LocalTime lastRefresh;
    private volatile String statusMessage = "Déconnecté";
    /** Vrai si le dernier appel RMI a reussi; faux en cas d'erreur reseau ou de session. */
    private volatile boolean connectionOk = true;

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public UserInfo getUserInfo() {
        return userInfo;
    }

    public void setUserInfo(UserInfo userInfo) {
        this.userInfo = userInfo;
        connectionOk = true;
        fireStatus("Connecté en tant que " + userInfo.getUsername() + " (" + userInfo.getRole() + ")");
    }

    /**
     * Efface la session courante (token invalide ou serveur redemarrage).
     * Les vues recevront un modelUpdated() et pourront proposer une reconnexion.
     */
    public void clearSession() {
        this.userInfo = null;
        this.parkings = new ArrayList<>();
        this.reservations = new ArrayList<>();
        this.history = new ArrayList<>();
        this.alerts = new ArrayList<>();
        this.parkingNames.clear();
        this.lastRefresh = null;
        connectionOk = false;
        fireStatus("Session expirée, reconnectez-vous.");
    }

    public List<ParkingStatusDto> getParkings() {
        return parkings;
    }

    public void setParkings(List<ParkingStatusDto> parkings) {
        this.parkings = parkings == null ? new ArrayList<>() : parkings;
        for (ParkingStatusDto p : this.parkings) {
            if (p.getParkingId() != null && p.getName() != null) {
                parkingNames.put(p.getParkingId(), p.getName());
            }
        }
    }

    /** Nom usuel d'un parking, ou son identifiant s'il n'a jamais ete recu. */
    public String parkingName(String parkingId) {
        return parkingId == null ? "-" : parkingNames.getOrDefault(parkingId, parkingId);
    }

    /** Heure de la derniere actualisation reussie, ou null avant la premiere. */
    public LocalTime getLastRefresh() {
        return lastRefresh;
    }

    public void setLastRefresh(LocalTime lastRefresh) {
        this.lastRefresh = lastRefresh;
    }

    public List<ReservationDto> getReservations() {
        return reservations;
    }

    public void setReservations(List<ReservationDto> reservations) {
        this.reservations = reservations == null ? new ArrayList<>() : reservations;
    }

    public List<HistoryEntryDto> getHistory() {
        return history;
    }

    public void setHistory(List<HistoryEntryDto> history) {
        this.history = history == null ? new ArrayList<>() : history;
    }

    public List<AlertDto> getAlerts() {
        return alerts;
    }

    public void setAlerts(List<AlertDto> alerts) {
        this.alerts = alerts == null ? new ArrayList<>() : alerts;
    }

    public String getStatusMessage() {
        return statusMessage;
    }

    /** Vrai si la derniere communication RMI s'est terminee sans erreur. */
    public boolean isConnectionOk() {
        return connectionOk;
    }

    public void fireStatus(String message) {
        this.statusMessage = message;
        fire();
    }

    public void fireStatus(String message, boolean ok) {
        this.statusMessage = message;
        this.connectionOk = ok;
        fire();
    }

    /** Notifie les vues sur le thread EDT, quel que soit le thread appelant. */
    public void fire() {
        if (SwingUtilities.isEventDispatchThread()) {
            notifyListeners();
        } else {
            SwingUtilities.invokeLater(this::notifyListeners);
        }
    }

    private void notifyListeners() {
        for (Listener l : new ArrayList<>(listeners)) {
            l.modelUpdated();
        }
    }

    public boolean isAdmin() {
        return userInfo != null && "ADMIN".equals(userInfo.getRole());
    }
}
