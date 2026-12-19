package com.parking.client;

import com.parking.common.Protocol;
import com.parking.common.remote.ParkingService;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/** Localisation du service RMI du serveur central. */
public final class ServiceLocator {

    private ServiceLocator() {
    }

    public static ParkingService lookup(String host, int port) throws Exception {
        Registry registry = LocateRegistry.getRegistry(host, port);
        return (ParkingService) registry.lookup(Protocol.RMI_SERVICE_NAME);
    }
}
