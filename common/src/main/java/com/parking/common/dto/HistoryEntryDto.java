package com.parking.common.dto;

import java.io.Serializable;

/** Entree de l'historique des operations et evenements. */
public class HistoryEntryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String timestamp;
    private String type;
    private String parkingId;
    private String actor;
    private String details;

    public HistoryEntryDto() {
    }

    public HistoryEntryDto(String timestamp, String type, String parkingId, String actor, String details) {
        this.timestamp = timestamp;
        this.type = type;
        this.parkingId = parkingId;
        this.actor = actor;
        this.details = details;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getParkingId() {
        return parkingId;
    }

    public void setParkingId(String parkingId) {
        this.parkingId = parkingId;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }
}
