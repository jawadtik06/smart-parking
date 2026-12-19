package com.parking.common;

import java.io.Serializable;

/** Erreur metier remontee au client RMI (place indisponible, reservation inconnue, etc.). */
public class ParkingServiceException extends Exception implements Serializable {

    private static final long serialVersionUID = 1L;

    public ParkingServiceException(String message) {
        super(message);
    }
}
