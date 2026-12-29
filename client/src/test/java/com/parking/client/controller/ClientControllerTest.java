package com.parking.client.controller;

import com.parking.client.model.ClientModel;
import com.parking.common.ParkingServiceException;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;
import com.parking.common.remote.ParkingService;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.rmi.RemoteException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du controleur MVC avec un service distant factice (aucun reseau): login,
 * rafraichissement coalesce, actions de reservation et expiration de session.
 */
class ClientControllerTest {

    /** Service factice pilotable, implementant le contrat RMI complet. */
    private static final class FakeService implements ParkingService {

        // Liste concurrente: ecrite par les SwingWorker, lue par le thread de test.
        final java.util.concurrent.CopyOnWriteArrayList<String> calls =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        volatile boolean refuseLogin;
        volatile boolean sessionExpired;
        volatile boolean refuseReserve;

        private ParkingServiceException sessionOrBusiness(String business) {
            return sessionExpired
                    ? new ParkingServiceException("Session invalide ou expiree.")
                    : new ParkingServiceException(business);
        }

        @Override
        public UserInfo login(String username, String password)
                throws RemoteException, ParkingServiceException {
            calls.add("login:" + username);
            if (refuseLogin) {
                throw new ParkingServiceException("Identifiants invalides.");
            }
            return new UserInfo("token-" + username, username,
                    "admin".equals(username) ? "ADMIN" : "USER");
        }

        @Override
        public List<ParkingStatusDto> getParkings(String token)
                throws RemoteException, ParkingServiceException {
            calls.add("getParkings");
            if (sessionExpired) {
                throw new ParkingServiceException("Session invalide ou expiree.");
            }
            return List.of(new ParkingStatusDto("PARKING_01", "Nom", "Ville", 10, 2, 1, 7,
                    0.2, "ONLINE", "t", 0L));
        }

        @Override
        public ParkingStatusDto getParking(String token, String parkingId)
                throws RemoteException, ParkingServiceException {
            calls.add("getParking");
            return getParkings(token).get(0);
        }

        @Override
        public List<ParkingStatusDto> searchParkings(String token, String query, String city, boolean onlyAvailable)
                throws RemoteException, ParkingServiceException {
            calls.add("search:" + query + "/" + city + "/" + onlyAvailable);
            return getParkings(token);
        }

        @Override
        public List<HistoryEntryDto> getHistory(String token, int limit)
                throws RemoteException, ParkingServiceException {
            calls.add("getHistory");
            return List.of(new HistoryEntryDto("t", "REGISTER", "PARKING_01", "SYSTEM", "d"));
        }

        @Override
        public ReservationDto reservePlace(String token, String parkingId)
                throws RemoteException, ParkingServiceException {
            calls.add("reservePlace:" + parkingId);
            if (sessionExpired || refuseReserve) {
                throw sessionOrBusiness("Aucune place disponible.");
            }
            return new ReservationDto("R1", parkingId, "P004", "user1", "t", "ACTIVE");
        }

        @Override
        public ReservationDto reserveSpecificPlace(String token, String parkingId, String placeId)
                throws RemoteException, ParkingServiceException {
            calls.add("reserveSpecific:" + parkingId + "/" + placeId);
            if (sessionExpired) {
                throw sessionOrBusiness("");
            }
            if (refuseReserve) {
                throw new ParkingServiceException("Place " + placeId + " deja reservee ou occupee");
            }
            return new ReservationDto("R2", parkingId, placeId, "user1", "t", "ACTIVE");
        }

        @Override
        public void cancelReservation(String token, String reservationId)
                throws RemoteException, ParkingServiceException {
            calls.add("cancel:" + reservationId);
        }

        @Override
        public void confirmArrival(String token, String reservationId)
                throws RemoteException, ParkingServiceException {
            calls.add("arrival:" + reservationId);
        }

        @Override
        public void releasePlace(String token, String reservationId)
                throws RemoteException, ParkingServiceException {
            calls.add("release:" + reservationId);
        }

        @Override
        public List<ReservationDto> getReservations(String token)
                throws RemoteException, ParkingServiceException {
            calls.add("getReservations");
            return List.of(new ReservationDto("R1", "PARKING_01", "P004", "user1", "t", "ACTIVE"));
        }

        @Override
        public List<AlertDto> getActiveAlerts(String token)
                throws RemoteException, ParkingServiceException {
            calls.add("getActiveAlerts");
            return List.of(new AlertDto("t", "PARKING_FULL", "PARKING_01", "complet", true));
        }

        @Override
        public List<ParkingStatusDto> getStatistics(String token)
                throws RemoteException, ParkingServiceException {
            calls.add("getStatistics");
            return getParkings(token);
        }

        @Override
        public String exportHistoryCsv(String token)
                throws RemoteException, ParkingServiceException {
            calls.add("exportHistory");
            return "timestamp;type\r\n";
        }

        @Override
        public String exportStatisticsCsv(String token)
                throws RemoteException, ParkingServiceException {
            calls.add("exportStats");
            return "parkingId;rate\r\n";
        }
    }

    /** Relance periodiquement une action jusqu'a ce que la condition devienne vraie. */
    private static void retryInvoke(long timeoutMs, Runnable action, java.util.function.BooleanSupplier c)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (c.getAsBoolean()) {
                return;
            }
            action.run();
            Thread.sleep(200);
        }
        assertTrue(c.getAsBoolean(), "condition non atteinte dans le delai imparti");
    }

    @Test
    void loginReussiRemplitLeModeleEtDeclencheUnRafraichissement() throws Exception {
        FakeService service = new FakeService();
        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, service);
        assertTrue(controller.login("user1", "user123".toCharArray()));
        assertEquals("user1", model.getUserInfo().getUsername());
        assertFalse(controller.isLastLoginNetworkError());
        retryInvoke(10000, () -> { }, () -> model.getParkings().size() == 1);
        retryInvoke(10000, () -> { }, () -> model.getReservations().size() == 1);
        retryInvoke(10000, () -> { }, () -> model.getHistory().size() == 1);
        retryInvoke(10000, () -> { }, () -> model.getAlerts().size() == 1);
        assertTrue(model.isConnectionOk());
        assertTrue(service.calls.contains("getParkings"));
        assertTrue(service.calls.contains("getReservations"));
        assertTrue(service.calls.contains("getHistory"));
        assertTrue(service.calls.contains("getActiveAlerts"));
    }

    @Test
    void loginRefuseTraduitSansMarquerUneErreurReseau() {
        FakeService service = new FakeService();
        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, service);
        service.refuseLogin = true;
        assertFalse(controller.login("user1", "mauvais".toCharArray()));
        assertEquals("Identifiants invalides.", controller.getLastLoginError());
        assertFalse(controller.isLastLoginNetworkError());
        assertNull(model.getUserInfo());
    }

    @Test
    void rafraichissementAppliqueLesFiltresActifs() throws Exception {
        FakeService service = new FakeService();
        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, service);
        controller.login("admin", "admin123".toCharArray());
        retryInvoke(10000, () -> { }, () -> service.calls.stream()
                .anyMatch(c -> c.equals("getParkings")));

        controller.search("centre", "ville", true);
        retryInvoke(10000, controller::refreshAll, () -> service.calls.stream()
                .anyMatch(c -> c.startsWith("search:centre/ville/true")));

        controller.clearSearch();
        retryInvoke(10000, controller::refreshAll, () -> service.calls.stream()
                .filter(c -> c.equals("getParkings")).count() >= 2);

        controller.search("aeroport", "", true);
        retryInvoke(10000, controller::refreshAll, () -> service.calls.stream()
                .anyMatch(c -> c.startsWith("search:aeroport/")
                        && c.endsWith("/true")));
        assertTrue(model.getParkings().size() >= 1);
    }

    @Test
    void filtreSansTexteTransmisAuServeur() throws Exception {
        // Regression: seule la presence d'un texte declenchait la recherche; filtrer
        // par ville ou par disponibilite seule renvoyait la liste complete.
        FakeService service = new FakeService();
        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, service);
        controller.login("admin", "admin123".toCharArray());

        controller.search("", "Rabat", false);
        retryInvoke(10000, () -> { }, () -> service.calls.contains("search:null/Rabat/false"));

        controller.search("", "", true);
        retryInvoke(10000, () -> { }, () -> service.calls.contains("search:null/null/true"));
    }

    @Test
    void refusDuServeurNEstPasUnePanneDeLiaison() throws Exception {
        FakeService service = new FakeService();
        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, service);
        controller.login("user1", "user123".toCharArray());
        retryInvoke(10000, () -> { }, () -> model.getParkings().size() == 1);

        AtomicBoolean wasDisconnected = new AtomicBoolean();
        model.addListener(() -> wasDisconnected.compareAndSet(false, !model.isConnectionOk()));
        service.refuseReserve = true;
        CountDownLatch failed = new CountDownLatch(1);
        controller.setActionNotifier((ok, msg) -> failed.countDown());
        controller.reserve("PARKING_01");
        assertTrue(failed.await(10, TimeUnit.SECONDS));
        javax.swing.SwingUtilities.invokeAndWait(() -> { });
        assertFalse(wasDisconnected.get());
    }

    @Test
    void actionsDeReservationInformentLEnvoiDErreurs() throws Exception {
        FakeService service = new FakeService();
        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, service);
        controller.login("user1", "user123".toCharArray());
        retryInvoke(10000, () -> { }, () -> !service.calls.isEmpty());

        CountDownLatch notified = new CountDownLatch(1);
        AtomicReference<String> message = new AtomicReference<>();
        controller.setActionNotifier((ok, msg) -> {
            message.set(msg);
            notified.countDown();
        });
        controller.reserve("PARKING_01");
        assertTrue(notified.await(10, TimeUnit.SECONDS));
        assertTrue(message.get().contains("P004"));
        assertTrue(service.calls.stream().anyMatch(c -> c.startsWith("reservePlace:PARKING_01")));

        service.refuseReserve = true;
        CountDownLatch failed = new CountDownLatch(1);
        AtomicBoolean success = new AtomicBoolean(true);
        AtomicReference<String> failureMessage = new AtomicReference<>();
        controller.setActionNotifier((ok, msg) -> {
            success.set(ok);
            failureMessage.set(msg);
            failed.countDown();
        });
        controller.reserveSpecificPlace("PARKING_01", "P003");
        assertTrue(failed.await(10, TimeUnit.SECONDS));
        assertFalse(success.get());
        assertEquals("Place P003 deja reservee ou occupee", failureMessage.get());
    }

    @Test
    void expirationDeSessionDetecteeEtPropagee() throws Exception {
        FakeService service = new FakeService();
        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, service);
        controller.login("user1", "user123".toCharArray());
        retryInvoke(10000, () -> { }, () -> model.getParkings().size() == 1);

        CountDownLatch expired = new CountDownLatch(1);
        controller.setSessionExpiredHandler(expired::countDown);
        service.sessionExpired = true;
        // Le rafraichissement est coalesce: on relance jusqu'a la detection de l'expiration.
        retryInvoke(10000, controller::refreshAll, () -> expired.getCount() == 0);
        assertTrue(expired.await(10, TimeUnit.SECONDS));
        retryInvoke(10000, () -> { }, () -> model.getUserInfo() == null);
        assertTrue(model.getParkings().isEmpty());
        assertTrue(model.getStatusMessage().contains("reconnectez-vous"));
    }

    @Test
    void exportCsvEcritLeContenuDuService() throws Exception {
        FakeService service = new FakeService();
        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, service);
        controller.login("admin", "admin123".toCharArray());
        retryInvoke(10000, () -> { }, () -> !service.calls.isEmpty());
        Path file = Files.createTempFile("export", ".csv");
        CountDownLatch done = new CountDownLatch(1);
        controller.setActionNotifier((ok, msg) -> done.countDown());
        controller.exportCsv(file.toFile(), true);
        assertTrue(done.await(10, TimeUnit.SECONDS));
        assertEquals("parkingId;rate\r\n", Files.readString(file));
        assertTrue(service.calls.contains("exportStats"));
    }
}
