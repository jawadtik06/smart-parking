package com.parking.scenario;

import com.parking.common.ParkingServiceException;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;
import com.parking.common.remote.ParkingService;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

/**
 * Client Java dedie: demonstrations et tests automatiques des services RMI.
 * Verifie communications (via l'etat consolide), reservations simultanees,
 * alertes de seuil, detection d'agent inactif, historique et exports CSV.
 *
 * Usage: java com.parking.scenario.ScenarioTest [hote] [port-rmi]
 */
public final class ScenarioTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 1099;
        ParkingService service = com.parking.clientstub.ServiceStub.lookup(host, port);

        System.out.println("=== SCENARIOS DE TEST: GESTION INTELLIGENTE DE PARKINGS ===");

        // 1. Authentification
        UserInfo admin = service.login("admin", "admin123");
        check("Login administrateur", "ADMIN".equals(admin.getRole()));
        UserInfo user = service.login("user1", "user123");
        check("Login utilisateur", "USER".equals(user.getRole()));
        boolean refused = false;
        try {
            service.login("admin", "mauvais");
        } catch (ParkingServiceException e) {
            refused = true;
        }
        check("Mauvais mot de passe refuse", refused);

        // 2. Agents enregistres (communications UDP/TCP)
        List<ParkingStatusDto> parkings = service.getParkings(admin.getToken());
        check("Trois parkings enregistres (REGISTER/UDP/TCP)", parkings.size() >= 3);
        check("Etats UDP consolides (places occupees > 0)",
                parkings.stream().anyMatch(p -> p.getOccupiedPlaces() > 0));

        // 3. Recherche et filtrage
        check("Recherche par identifiant", !service.searchParkings(admin.getToken(),
                "PARKING_01", "", false).isEmpty());
        check("Filtrage par ville", service.searchParkings(admin.getToken(),
                "", "Aeroport", false).stream().allMatch(p -> p.getCity().contains("Aeroport")));
        List<ParkingStatusDto> withPlaces = service.searchParkings(admin.getToken(),
                "", "", true);
        check("Filtrage disponibilite", withPlaces.stream().allMatch(p -> p.getAvailablePlaces() > 0));

        // 4. Concurrence: reservations simultanees sans double attribution
        List<ReservationDto> results = new CopyOnWriteArrayList<>();
        List<Exception> errors = new CopyOnWriteArrayList<>();
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    start.await();
                    results.add(service.reservePlace(admin.getToken(), "PARKING_01"));
                } catch (Exception e) {
                    errors.add(e);
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        done.await();
        long distinctPlaces = results.stream().map(ReservationDto::getPlaceId).distinct().count();
        check("8 reservations simultanees reussies", results.size() == threads);
        check("Aucune place attribuee deux fois (concurrence maitrisee)",
                distinctPlaces == results.size());

        // 5. Double reservation d'une meme place interdite
        ReservationDto first = results.get(0);
        boolean doubleBooked = false;
        try {
            service.reserveSpecificPlace(admin.getToken(), "PARKING_01", first.getPlaceId());
        } catch (ParkingServiceException e) {
            doubleBooked = true;
        }
        check("Double reservation de la place " + first.getPlaceId() + " refusee", doubleBooked);

        // 6. Cycle de vie complet: arrivee puis liberation
        ReservationDto lifecycle = results.get(1);
        service.confirmArrival(admin.getToken(), lifecycle.getReservationId());
        service.releasePlace(admin.getToken(), lifecycle.getReservationId());
        ReservationDto after = service.getReservations(admin.getToken()).stream()
                .filter(r -> r.getReservationId().equals(lifecycle.getReservationId()))
                .findFirst().orElseThrow();
        check("Cycle reserve -> arrivee -> liberation (statut COMPLETED)",
                ReservationDto.STATUS_COMPLETED.equals(after.getStatus()));

        // 7. Annulation
        ReservationDto toCancel = results.get(2);
        service.cancelReservation(admin.getToken(), toCancel.getReservationId());
        ReservationDto cancelled = service.getReservations(admin.getToken()).stream()
                .filter(r -> r.getReservationId().equals(toCancel.getReservationId()))
                .findFirst().orElseThrow();
        check("Annulation de reservation", ReservationDto.STATUS_CANCELLED.equals(cancelled.getStatus()));

        // 8. Visibilite par role: un utilisateur ne voit que ses reservations
        List<ReservationDto> userReservations = service.getReservations(user.getToken());
        check("L'utilisateur ne voit pas les reservations d'autrui",
                userReservations.stream().noneMatch(r -> !r.getUsername().equals("user1")));

        // 9. Alertes: seuil d'occupation et parking complet (agent PARKING_03 rempli vite)
        boolean thresholdOrFullSeen = waitFor(90_000, () -> service.getActiveAlerts(admin.getToken()).stream()
                .anyMatch(a -> a.getAlertType().equals("OCCUPANCY_THRESHOLD")
                        || a.getAlertType().equals("PARKING_FULL")));
        check("Alerte de seuil/parking complet diffusee", thresholdOrFullSeen);

        // 10. Detection d'un agent inactif (coupure simulee de PARKING_03)
        boolean offlineSeen = waitFor(120_000, () -> service.getParkings(admin.getToken()).stream()
                .filter(p -> p.getParkingId().equals("PARKING_03"))
                .anyMatch(p -> "OFFLINE".equals(p.getAgentStatus())));
        check("Agent PARKING_03 declare OFFLINE apres coupure", offlineSeen);
        boolean onlineBack = waitFor(120_000, () -> service.getParkings(admin.getToken()).stream()
                .filter(p -> p.getParkingId().equals("PARKING_03"))
                .anyMatch(p -> "ONLINE".equals(p.getAgentStatus())));
        check("Agent PARKING_03 de retour apres retablissement", onlineBack);

        // 11. Historique et evenements TCP
        List<HistoryEntryDto> history = service.getHistory(admin.getToken(), 500);
        check("Historique alimente (registres, reservations, evenements)", history.size() >= 12);
        check("Evenements TCP enregistres",
                history.stream().anyMatch(h -> h.getType().startsWith("EVENT_")
                        || "REGISTER".equals(h.getType())));
        check("Detection d'inactivite historisee",
                history.stream().anyMatch(h -> "AGENT_OFFLINE".equals(h.getType())));

        // 12. Statistiques et exports CSV (role administrateur)
        String statsCsv = service.exportStatisticsCsv(admin.getToken());
        check("Export CSV des statistiques", statsCsv.split("\r?\n").length >= 2);
        String historyCsv = service.exportHistoryCsv(admin.getToken());
        check("Export CSV de l'historique", historyCsv.split("\r?\n").length >= 2);
        boolean exportDenied = false;
        try {
            service.exportHistoryCsv(user.getToken());
        } catch (ParkingServiceException e) {
            exportDenied = true;
        }
        check("Export reserve a l'administrateur", exportDenied);

        System.out.printf(Locale.ROOT, "%n=== RESULTATS: %d reussi(s), %d echec(s) ===%n", passed, failed);
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void check(String label, boolean ok) {
        System.out.printf("[%s] %s%n", ok ? "OK " : "KO ", label);
        if (ok) {
            passed++;
        } else {
            failed++;
        }
    }

    private interface Condition {
        boolean holds() throws Exception;
    }

    private static boolean waitFor(long timeoutMs, Condition condition) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            try {
                if (condition.holds()) {
                    return true;
                }
                Thread.sleep(1000);
            } catch (Exception e) {
                return false;
            }
        }
        return false;
    }
}
