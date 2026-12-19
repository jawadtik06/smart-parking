package com.parking.client.model;

import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Modele MVC cote client: cache local des donnees distantes, notifie les vues.
 */
public final class ClientModel {

    public interface Listener {
        void modelUpdated();
    }

    private final List<Listener> listeners = new ArrayList<>();

    private UserInfo userInfo;
    private List<ParkingStatusDto> parkings = new ArrayList<>();
    private List<ReservationDto> reservations = new ArrayList<>();
    private List<HistoryEntryDto> history = new ArrayList<>();
    private List<AlertDto> alerts = new ArrayList<>();
    private String statusMessage = "Deconnecte";

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public UserInfo getUserInfo() {
        return userInfo;
    }

    public void setUserInfo(UserInfo userInfo) {
        this.userInfo = userInfo;
        fireStatus("Connecte en tant que " + userInfo.getUsername() + " (" + userInfo.getRole() + ")");
    }

    public List<ParkingStatusDto> getParkings() {
        return parkings;
    }

    public void setParkings(List<ParkingStatusDto> parkings) {
        this.parkings = parkings == null ? new ArrayList<>() : parkings;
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

    public void fireStatus(String message) {
        this.statusMessage = message;
        fire();
    }

    public void fire() {
        for (Listener l : new ArrayList<>(listeners)) {
            l.modelUpdated();
        }
    }

    public boolean isAdmin() {
        return userInfo != null && "ADMIN".equals(userInfo.getRole());
    }
}
