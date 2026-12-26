package com.parking.common;

import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;
import com.parking.common.remote.ParkingService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.rmi.Remote;
import java.rmi.RemoteException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Constantes de protocole, contrat RMI et serialisabilite des DTO transportes. */
class ProtocolTest {

    @Test
    void portsEtNomsDuProtocole() {
        assertEquals(6000, Protocol.DEFAULT_UDP_PORT);
        assertEquals(6001, Protocol.DEFAULT_TCP_PORT);
        assertEquals(1099, Protocol.DEFAULT_RMI_PORT);
        assertEquals("ParkingService", Protocol.RMI_SERVICE_NAME);
        assertEquals("REGISTER", Protocol.MSG_REGISTER);
        assertEquals("STATE", Protocol.MSG_STATE);
        assertEquals("EVENT", Protocol.MSG_EVENT);
        assertEquals("RESERVE_PLACE", Protocol.CMD_RESERVE_PLACE);
        assertEquals("SYNC", Protocol.CMD_SYNC);
        assertEquals("FREE", Protocol.PLACE_FREE);
        assertEquals("RESERVED", Protocol.PLACE_RESERVED);
        assertEquals("OCCUPIED", Protocol.PLACE_OCCUPIED);
        assertEquals("ONLINE", Protocol.AGENT_ONLINE);
        assertEquals("OFFLINE", Protocol.AGENT_OFFLINE);
    }

    @Test
    void serviceDistantEstUneInterfaceRemoteEtDeclareLesExceptionsDocumentees() throws Exception {
        assertTrue(Remote.class.isAssignableFrom(ParkingService.class));
        // Chaque methode du service declare RemoteException et ParkingServiceException.
        for (java.lang.reflect.Method m : ParkingService.class.getMethods()) {
            long remotes = java.util.Arrays.stream(m.getExceptionTypes())
                    .filter(RemoteException.class::isAssignableFrom).count();
            assertEquals(1, remotes, "RemoteException attendue sur " + m.getName());
            assertTrue(java.util.Arrays.stream(m.getExceptionTypes())
                    .anyMatch(ParkingServiceException.class::isAssignableFrom),
                    "ParkingServiceException attendue sur " + m.getName());
        }
    }

    @Test
    void exceptionMetierEstSerializable() throws Exception {
        ParkingServiceException e = new ParkingServiceException("place prise");
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(bos)) {
            oos.writeObject(e);
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bos.toByteArray()))) {
            ParkingServiceException back = (ParkingServiceException) ois.readObject();
            assertEquals("place prise", back.getMessage());
        }
    }

    @Test
    void dtosSontSerializablesAvecLeursChamps() throws Exception {
        ParkingStatusDto p = new ParkingStatusDto("PARKING_01", "Nom", "Ville", 40, 10, 2, 28,
                0.25, "ONLINE", "2026-12-26T10:00:00", 1L);
        ReservationDto r = new ReservationDto("R1", "PARKING_01", "P003", "admin", "t", "ACTIVE");
        HistoryEntryDto h = new HistoryEntryDto("t", "REGISTER", "PARKING_01", "SYSTEM", "d");
        AlertDto a = new AlertDto("t", "PARKING_FULL", "PARKING_01", "complet", true);
        UserInfo u = new UserInfo("tok", "admin", "ADMIN");

        assertEquals("PARKING_01", p.getParkingId());
        assertEquals(28, p.getAvailablePlaces());
        assertEquals("P003", r.getPlaceId());
        assertEquals("ACTIVE", ReservationDto.STATUS_ACTIVE);
        assertEquals("IN_USE", ReservationDto.STATUS_IN_USE);
        assertEquals("CANCELLED", ReservationDto.STATUS_CANCELLED);
        assertEquals("COMPLETED", ReservationDto.STATUS_COMPLETED);
        assertEquals("REGISTER", h.getType());
        assertTrue(a.isActive());
        assertEquals("ADMIN", UserInfo.ROLE_ADMIN);
        assertEquals("USER", UserInfo.ROLE_USER);

        // Constructeurs vides (deserialisation RMI) et accesseurs en ecriture.
        ParkingStatusDto p2 = new ParkingStatusDto();
        p2.setParkingId("X");
        assertEquals("X", p2.getParkingId());
        ReservationDto r2 = new ReservationDto();
        r2.setStatus(ReservationDto.STATUS_COMPLETED);
        assertEquals(ReservationDto.STATUS_COMPLETED, r2.getStatus());
        HistoryEntryDto h2 = new HistoryEntryDto();
        h2.setDetails("d");
        assertEquals("d", h2.getDetails());
        AlertDto a2 = new AlertDto();
        a2.setActive(false);
        assertNull(a2.getAlertType());
        UserInfo u2 = new UserInfo();
        u2.setRole("USER");
        assertEquals("USER", u2.getRole());

        for (Object dto : new Object[]{p, r, h, a, u}) {
            assertInstanceOf(java.io.Serializable.class, dto);
        }
    }
}
