package com.parking.server;

import com.parking.common.ParkingServiceException;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;
import com.parking.common.remote.ParkingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.rmi.server.UnicastRemoteObject;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du service RMI: jetons, roles, reservations et surtout la correction
 * documentee au chapitre Bilan (un utilisateur ne peut plus agir sur une
 * reservation qui ne lui appartient pas).
 */
class RmiParkingServiceImplTest {

    @TempDir
    Path tempDir;

    private ParkingService service;
    private ParkingRegistry registry;

    private ParkingService newService() throws Exception {
        ServerConfig config = TestSupport.serverConfig(tempDir, 20000, 0.8);
        registry = new ParkingRegistry(config);
        registry.registerAgent("PARKING_01", "Parking Test", "Ville", 8,
                new PrintWriter(new StringWriter(), true));
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("type", "STATE");
        state.put("parkingId", "PARKING_01");
        state.put("occupiedIds", java.util.List.of("P001"));
        registry.applyAgentMessage(state);
        UserStore users = new UserStore(TestSupport.usersFile(tempDir));
        service = new RmiParkingServiceImpl(registry, users);
        return service;
    }

    @AfterEach
    void unexport() {
        if (service != null) {
            try {
                UnicastRemoteObject.unexportObject(service, true);
            } catch (Exception ignored) {
                // meilleur effort
            }
        }
    }

    @Test
    void loginJetonsEtConsultations() throws Exception {
        ParkingService svc = newService();
        UserInfo admin = svc.login("admin", "admin123");
        UserInfo user = svc.login("user1", "user123");
        assertEquals("ADMIN", admin.getRole());
        assertEquals("USER", user.getRole());
        assertEquals(1, svc.getParkings(admin.getToken()).size());
        assertEquals(8, svc.getParking(user.getToken(), "PARKING_01").getTotalPlaces());
        assertEquals(1, svc.getParking(user.getToken(), "PARKING_01").getOccupiedPlaces());
        assertEquals(1, svc.searchParkings(admin.getToken(), "PARKING_01", "", false).size());
        assertTrue(svc.getActiveAlerts(admin.getToken()).size() >= 0);
        assertTrue(svc.getHistory(admin.getToken(), 10).size() >= 1);
    }

    @Test
    void jetonInvalideRefuseSurToutesLesMethodes() throws Exception {
        ParkingService svc = newService();
        assertThrows(ParkingServiceException.class, () -> svc.getParkings("jeton-absent"));
        assertThrows(ParkingServiceException.class,
                () -> svc.getParking("jeton-absent", "PARKING_01"));
        assertThrows(ParkingServiceException.class,
                () -> svc.searchParkings("jeton-absent", "", "", false));
        assertThrows(ParkingServiceException.class, () -> svc.getHistory("jeton-absent", 5));
        assertThrows(ParkingServiceException.class,
                () -> svc.reservePlace("jeton-absent", "PARKING_01"));
        assertThrows(ParkingServiceException.class,
                () -> svc.reserveSpecificPlace("jeton-absent", "PARKING_01", "P003"));
        assertThrows(ParkingServiceException.class,
                () -> svc.cancelReservation("jeton-absent", "R1"));
        assertThrows(ParkingServiceException.class,
                () -> svc.confirmArrival("jeton-absent", "R1"));
        assertThrows(ParkingServiceException.class,
                () -> svc.releasePlace("jeton-absent", "R1"));
        assertThrows(ParkingServiceException.class, () -> svc.getReservations("jeton-absent"));
        assertThrows(ParkingServiceException.class, () -> svc.getActiveAlerts("jeton-absent"));
        assertThrows(ParkingServiceException.class, () -> svc.getStatistics("jeton-absent"));
        assertThrows(ParkingServiceException.class, () -> svc.exportHistoryCsv("jeton-absent"));
        assertThrows(ParkingServiceException.class, () -> svc.exportStatisticsCsv("jeton-absent"));
    }

    @Test
    void mauvaisIdentifiantsEtParkingInconnuRefuses() throws Exception {
        ParkingService svc = newService();
        assertThrows(ParkingServiceException.class, () -> svc.login("admin", "faux"));
        UserInfo admin = svc.login("admin", "admin123");
        assertThrows(ParkingServiceException.class,
                () -> svc.getParking(admin.getToken(), "PARKING_XX"));
        assertThrows(ParkingServiceException.class,
                () -> svc.reservePlace(admin.getToken(), "PARKING_XX"));
    }

    @Test
    void unUtilisateurNePeutPasAgirSurLaReservationDAutrui() throws Exception {
        ParkingService svc = newService();
        UserInfo admin = svc.login("admin", "admin123");
        UserInfo user = svc.login("user1", "user123");

        ReservationDto adminRes = svc.reservePlace(admin.getToken(), "PARKING_01");
        assertEquals(ReservationDto.STATUS_ACTIVE, adminRes.getStatus());

        ParkingServiceException cancel = assertThrows(ParkingServiceException.class,
                () -> svc.cancelReservation(user.getToken(), adminRes.getReservationId()));
        assertEquals("Cette reservation ne vous appartient pas.", cancel.getMessage());
        ParkingServiceException arrival = assertThrows(ParkingServiceException.class,
                () -> svc.confirmArrival(user.getToken(), adminRes.getReservationId()));
        assertEquals("Cette reservation ne vous appartient pas.", arrival.getMessage());
        ParkingServiceException release = assertThrows(ParkingServiceException.class,
                () -> svc.releasePlace(user.getToken(), adminRes.getReservationId()));
        assertEquals("Cette reservation ne vous appartient pas.", release.getMessage());

        // L'administrateur et le proprietaire conservent les droits documentes.
        svc.confirmArrival(admin.getToken(), adminRes.getReservationId());
        svc.releasePlace(admin.getToken(), adminRes.getReservationId());

        ReservationDto userRes = svc.reserveSpecificPlace(user.getToken(), "PARKING_01", "P004");
        assertEquals("P004", userRes.getPlaceId());
        // Le proprietaire conduit le cycle de vie de sa reservation...
        svc.confirmArrival(user.getToken(), userRes.getReservationId());
        svc.releasePlace(user.getToken(), userRes.getReservationId());
        assertEquals(ReservationDto.STATUS_COMPLETED, svc.getReservations(user.getToken()).stream()
                .filter(r -> r.getReservationId().equals(userRes.getReservationId()))
                .map(ReservationDto::getStatus).findFirst().orElseThrow());
        // ...et l'administrateur peut agir sur une reservation d'un utilisateur.
        ReservationDto userRes2 = svc.reservePlace(user.getToken(), "PARKING_01");
        svc.cancelReservation(admin.getToken(), userRes2.getReservationId());
        assertEquals(ReservationDto.STATUS_CANCELLED, svc.getReservations(user.getToken()).stream()
                .filter(r -> r.getReservationId().equals(userRes2.getReservationId()))
                .map(ReservationDto::getStatus).findFirst().orElseThrow());
    }

    @Test
    void rolesSurListeReservationsStatistiquesEtExports() throws Exception {
        ParkingService svc = newService();
        UserInfo admin = svc.login("admin", "admin123");
        UserInfo user = svc.login("user1", "user123");
        svc.reservePlace(admin.getToken(), "PARKING_01");
        ReservationDto userRes = svc.reservePlace(user.getToken(), "PARKING_01");

        assertEquals(2, svc.getReservations(admin.getToken()).size());
        assertEquals(1, svc.getReservations(user.getToken()).size());
        assertEquals(userRes.getReservationId(),
                svc.getReservations(user.getToken()).get(0).getReservationId());

        assertEquals(1, svc.getStatistics(admin.getToken()).size());
        assertTrue(svc.exportStatisticsCsv(admin.getToken()).startsWith("parkingId;"));
        assertTrue(svc.exportHistoryCsv(admin.getToken()).startsWith("timestamp;"));
        assertThrows(ParkingServiceException.class, () -> svc.exportHistoryCsv(user.getToken()));
        assertThrows(ParkingServiceException.class, () -> svc.exportStatisticsCsv(user.getToken()));
    }

    @Test
    void reservationRefuseeDansUnParkingHorsLigne() throws Exception {
        ParkingService svc = newService();
        UserInfo admin = svc.login("admin", "admin123");
        Map<String, Object> bye = new LinkedHashMap<>();
        bye.put("type", "BYE");
        bye.put("parkingId", "PARKING_01");
        registry.applyAgentMessage(bye);
        ParkingServiceException e = assertThrows(ParkingServiceException.class,
                () -> svc.reservePlace(admin.getToken(), "PARKING_01"));
        assertTrue(e.getMessage().contains("agent hors ligne"));
    }

    @Test
    void placeDejaReserveeRefuseeEtDisponibilitesCoherentes() throws Exception {
        ParkingService svc = newService();
        UserInfo admin = svc.login("admin", "admin123");
        ReservationDto first = svc.reserveSpecificPlace(admin.getToken(), "PARKING_01", "P003");
        ParkingServiceException e = assertThrows(ParkingServiceException.class,
                () -> svc.reserveSpecificPlace(admin.getToken(), "PARKING_01", "P003"));
        assertTrue(e.getMessage().contains("deja reservee ou occupee"));
        ParkingStatusDto dto = svc.getParking(admin.getToken(), "PARKING_01");
        assertEquals(1, dto.getOccupiedPlaces());
        assertEquals(1, dto.getReservedPlaces());
        assertEquals(6, dto.getAvailablePlaces());
        assertEquals(first.getPlaceId(), "P003");
    }
}
