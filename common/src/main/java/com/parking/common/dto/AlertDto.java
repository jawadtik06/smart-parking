package com.parking.common.dto;

import java.io.Serializable;

/** Alerte diffusee aux utilisateurs (seuil d'occupation, parking complet, agent inactif, anomalie). */
public class AlertDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String timestamp;
    private String alertType;   // OCCUPANCY_THRESHOLD, PARKING_FULL, AGENT_OFFLINE, AGENT_ONLINE, ANOMALY
    private String parkingId;
    private String message;
    private boolean active;

    public AlertDto() {
    }

    public AlertDto(String timestamp, String alertType, String parkingId, String message, boolean active) {
        this.timestamp = timestamp;
        this.alertType = alertType;
        this.parkingId = parkingId;
        this.message = message;
        this.active = active;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getAlertType() {
        return alertType;
    }

    public void setAlertType(String alertType) {
        this.alertType = alertType;
    }

    public String getParkingId() {
        return parkingId;
    }

    public void setParkingId(String parkingId) {
        this.parkingId = parkingId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
