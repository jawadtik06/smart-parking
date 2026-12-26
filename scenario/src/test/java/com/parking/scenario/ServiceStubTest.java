package com.parking.scenario;

import com.parking.clientstub.ServiceStub;
import org.junit.jupiter.api.Test;

import java.net.ServerSocket;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests du localisateur RMI du client de scenarios (echecs explicites hors serveur). */
class ServiceStubTest {

    @Test
    void lookupSansServeurRMIechoueProprement() throws Exception {
        int port;
        try (ServerSocket probe = new ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        assertThrows(Exception.class, () -> ServiceStub.lookup("127.0.0.1", port));
        assertThrows(Exception.class, () -> ServiceStub.lookup("127.0.0.1", 1));
    }
}
