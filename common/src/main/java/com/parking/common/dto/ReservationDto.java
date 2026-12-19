package com.parking.common.dto;

import java.io.Serializable;

/** Reservation d'une place, transportee par RMI vers l'interface. */
public class ReservationDto implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_IN_USE = "IN_USE";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_COMPLETED = "COMPLETED";

    private String reservationId;
    private String parkingId;
    private String placeId;
    private String username;
    private String createdAt;
    private String status; // ACTIVE, IN_USE, CANCELLED, COMPLETED

    public ReservationDto() {
    }

    public ReservationDto(String reservationId, String parkingId, String placeId, String username,
                          String createdAt, String status) {
        this.reservationId = reservationId;
        this.parkingId = parkingId;
        this.placeId = placeId;
        this.username = username;
        this.createdAt = createdAt;
        this.status = status;
    }

    public String getReservationId() {
        return reservationId;
    }

    public void setReservationId(String reservationId) {
        this.reservationId = reservationId;
    }

    public String getParkingId() {
        return parkingId;
    }

    public void setParkingId(String parkingId) {
        this.parkingId = parkingId;
    }

    public String getPlaceId() {
        return placeId;
    }

    public void setPlaceId(String placeId) {
        this.placeId = placeId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
