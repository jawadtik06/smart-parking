package com.parking.client.model;

import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests du modele MVC client: etat de session, listes defensives, notifications EDT. */
class ClientModelTest {

    @Test
    void sessionUtilisateurEtStatutAdmin() {
        ClientModel model = new ClientModel();
        assertNull(model.getUserInfo());
        assertFalse(model.isAdmin());
        assertEquals("Déconnecté", model.getStatusMessage());
        model.setUserInfo(new UserInfo("tok", "user1", "USER"));
        assertEquals("user1", model.getUserInfo().getUsername());
        assertFalse(model.isAdmin());
        model.setUserInfo(new UserInfo("tok2", "admin", "ADMIN"));
        assertTrue(model.isAdmin());
        assertTrue(model.isConnectionOk());
    }

    @Test
    void listesRemplaceesEtValeursNullesNeutralisees() {
        ClientModel model = new ClientModel();
        model.setParkings(List.of(new ParkingStatusDto("P1", "n", "v", 1, 0, 0, 1,
                0d, "ONLINE", "-", 0L)));
        model.setReservations(List.of(new ReservationDto("R1", "P1", "P001", "admin", "t", "ACTIVE")));
        model.setHistory(List.of(new HistoryEntryDto("t", "REGISTER", "P1", "SYSTEM", "d")));
        model.setAlerts(List.of(new AlertDto("t", "ANOMALY", "P1", "m", true)));
        assertEquals(1, model.getParkings().size());
        assertEquals(1, model.getReservations().size());
        assertEquals(1, model.getHistory().size());
        assertEquals(1, model.getAlerts().size());

        model.setParkings(null);
        model.setReservations(null);
        model.setHistory(null);
        model.setAlerts(null);
        assertTrue(model.getParkings().isEmpty());
        assertTrue(model.getReservations().isEmpty());
        assertTrue(model.getHistory().isEmpty());
        assertTrue(model.getAlerts().isEmpty());
    }

    @Test
    void clearSessionReinitialiseLesDonnees() {
        ClientModel model = new ClientModel();
        model.setUserInfo(new UserInfo("tok", "admin", "ADMIN"));
        model.setParkings(List.of(new ParkingStatusDto()));
        model.setReservations(List.of(new ReservationDto()));
        model.setHistory(List.of(new HistoryEntryDto()));
        model.setAlerts(List.of(new AlertDto()));
        model.clearSession();
        assertNull(model.getUserInfo());
        assertFalse(model.isAdmin());
        assertTrue(model.getParkings().isEmpty());
        assertTrue(model.getReservations().isEmpty());
        assertTrue(model.getHistory().isEmpty());
        assertTrue(model.getAlerts().isEmpty());
        assertFalse(model.isConnectionOk());
        assertTrue(model.getStatusMessage().contains("Session expirée"));
    }

    @Test
    void notificationDesVuesToujoursDiffusee() throws Exception {
        ClientModel model = new ClientModel();
        CountDownLatch notified = new CountDownLatch(1);
        model.addListener(notified::countDown);
        model.setUserInfo(new UserInfo("tok", "user1", "USER"));
        assertTrue(notified.await(10, TimeUnit.SECONDS),
                "le modele doit notifier ses vues (via l'EDT si necessaire)");
    }

    @Test
    void statutEtDrapeauDeConnexionMisAJour() {
        ClientModel model = new ClientModel();
        model.fireStatus("Derniere mise a jour", true);
        assertEquals("Derniere mise a jour", model.getStatusMessage());
        assertTrue(model.isConnectionOk());
        model.fireStatus("Echec: Place P003 deja reservee ou occupee", false);
        assertEquals("Echec: Place P003 deja reservee ou occupee", model.getStatusMessage());
        assertFalse(model.isConnectionOk());
    }

    @Test
    void nomDeParkingConserveQuandUnFiltreMasqueLeParking() {
        ClientModel model = new ClientModel();
        model.setParkings(List.of(new ParkingStatusDto("P1", "Gare", "v", 1, 0, 0, 1,
                0d, "ONLINE", "-", 0L)));
        model.setParkings(List.of());
        assertEquals("Gare", model.parkingName("P1"));
        assertEquals("P2", model.parkingName("P2"));
        model.clearSession();
        assertEquals("P1", model.parkingName("P1"));
    }
}
