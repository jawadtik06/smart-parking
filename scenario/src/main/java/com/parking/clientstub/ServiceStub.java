package com.parking.clientstub;

import com.parking.common.Protocol;
import com.parking.common.remote.ParkingService;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/** Acces au service RMI pour le client de test. */
public final class ServiceStub {

    private ServiceStub() {
    }

    public static ParkingService lookup(String host, int port) throws Exception {
        Registry registry = LocateRegistry.getRegistry(host, port);
        return (ParkingService) registry.lookup(Protocol.RMI_SERVICE_NAME);
    }
}
