package com.parking.common.dto;

import java.io.Serializable;

/** Vue consolidatee d'un parking destinee a l'interface (RMI). */
public class ParkingStatusDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String parkingId;
    private String name;
    private String city;
    private int totalPlaces;
    private int occupiedPlaces;
    private int reservedPlaces;
    private int availablePlaces;
    private double occupancyRate;
    private String agentStatus;      // ONLINE / OFFLINE
    private String lastSeen;         // horodatage ISO du dernier message recu
    private long lastSeenEpochMs;

    public ParkingStatusDto() {
    }

    public ParkingStatusDto(String parkingId, String name, String city, int totalPlaces, int occupiedPlaces,
                            int reservedPlaces, int availablePlaces, double occupancyRate, String agentStatus,
                            String lastSeen, long lastSeenEpochMs) {
        this.parkingId = parkingId;
        this.name = name;
        this.city = city;
        this.totalPlaces = totalPlaces;
        this.occupiedPlaces = occupiedPlaces;
        this.reservedPlaces = reservedPlaces;
        this.availablePlaces = availablePlaces;
        this.occupancyRate = occupancyRate;
        this.agentStatus = agentStatus;
        this.lastSeen = lastSeen;
        this.lastSeenEpochMs = lastSeenEpochMs;
    }

    public String getParkingId() {
        return parkingId;
    }

    public void setParkingId(String parkingId) {
        this.parkingId = parkingId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public int getTotalPlaces() {
        return totalPlaces;
    }

    public void setTotalPlaces(int totalPlaces) {
        this.totalPlaces = totalPlaces;
    }

    public int getOccupiedPlaces() {
        return occupiedPlaces;
    }

    public void setOccupiedPlaces(int occupiedPlaces) {
        this.occupiedPlaces = occupiedPlaces;
    }

    public int getReservedPlaces() {
        return reservedPlaces;
    }

    public void setReservedPlaces(int reservedPlaces) {
        this.reservedPlaces = reservedPlaces;
    }

    public int getAvailablePlaces() {
        return availablePlaces;
    }

    public void setAvailablePlaces(int availablePlaces) {
        this.availablePlaces = availablePlaces;
    }

    public double getOccupancyRate() {
        return occupancyRate;
    }

    public void setOccupancyRate(double occupancyRate) {
        this.occupancyRate = occupancyRate;
    }

    public String getAgentStatus() {
        return agentStatus;
    }

    public void setAgentStatus(String agentStatus) {
        this.agentStatus = agentStatus;
    }

    public String getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(String lastSeen) {
        this.lastSeen = lastSeen;
    }

    public long getLastSeenEpochMs() {
        return lastSeenEpochMs;
    }

    public void setLastSeenEpochMs(long lastSeenEpochMs) {
        this.lastSeenEpochMs = lastSeenEpochMs;
    }
}
