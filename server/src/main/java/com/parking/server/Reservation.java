package com.parking.server;

/** Reservation interne au serveur central. */
public final class Reservation {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_IN_USE = "IN_USE";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_COMPLETED = "COMPLETED";

    public final String id;
    public final String parkingId;
    public final String placeId;
    public final String username;
    public final String createdAt;
    public volatile String status;

    public Reservation(String id, String parkingId, String placeId, String username, String createdAt) {
        this.id = id;
        this.parkingId = parkingId;
        this.placeId = placeId;
        this.username = username;
        this.createdAt = createdAt;
        this.status = STATUS_ACTIVE;
    }
}
