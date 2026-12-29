package com.parking.server;

import com.parking.common.Json;
import com.parking.common.ParkingServiceException;
import com.parking.common.Protocol;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du coeur metier: enregistrement des agents, application des etats UDP,
 * cycle de vie des reservations, verrou par parking, droits de proprietaire,
 * alertes, historique, recherche, statistiques et detection d'inactivite.
 */
class ParkingRegistryTest {

    @TempDir
    Path tempDir;

    private static final class Ctx {
        final ParkingRegistry registry;
        final StringWriter commands = new StringWriter();
        final PrintWriter link;

        Ctx(ParkingRegistry registry) {
            this.registry = registry;
            this.link = new PrintWriter(commands, true);
        }
    }

    private Ctx newCtx(int totalPlaces) throws IOException {
        return newCtx(totalPlaces, 20000, 0.8);
    }

    private Ctx newCtx(int totalPlaces, long inactivityMs, double threshold) throws IOException {
        ServerConfig config = TestSupport.serverConfig(tempDir, inactivityMs, threshold);
        ParkingRegistry registry = new ParkingRegistry(config);
        Ctx ctx = new Ctx(registry);
        ctx.registry.registerAgent("PARKING_01", "Parking Test", "Ville", totalPlaces, ctx.link);
        return ctx;
    }

    private static Map<String, Object> message(String json) {
        return Json.parseObject(json);
    }

    private static void applyState(Ctx ctx, String... occupiedIds) {
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("type", Protocol.MSG_STATE);
        msg.put("parkingId", "PARKING_01");
        msg.put("occupiedIds", List.of(occupiedIds));
        ctx.registry.applyAgentMessage(msg);
    }

    private static void applyEvent(Ctx ctx, String eventType) {
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("type", Protocol.MSG_EVENT);
        msg.put("parkingId", "PARKING_01");
        msg.put("eventType", eventType);
        msg.put("message", "evenement de test");
        ctx.registry.applyAgentEvent(msg, ctx.link);
    }

    /** Statut courant d'une reservation, relu depuis le registre (le DTO initial est un cliché). */
    private static String statusOf(Ctx ctx, String reservationId) {
        return ctx.registry.reservationDtos("admin", true).stream()
                .filter(r -> r.getReservationId().equals(reservationId))
                .map(ReservationDto::getStatus)
                .findFirst().orElse("<absente>");
    }

    // ------------------------------------------------------------------
    // Enregistrement et etats UDP
    // ------------------------------------------------------------------

    @Test
    void enregistrementInitialiseLEtatEtEmetSYNC() throws Exception {
        Ctx ctx = newCtx(10);
        ParkingStatusDto dto = ctx.registry.parkingDto("PARKING_01");
        assertEquals("PARKING_01", dto.getParkingId());
        assertEquals("Parking Test", dto.getName());
        assertEquals("Ville", dto.getCity());
        assertEquals(10, dto.getTotalPlaces());
        assertEquals(Protocol.AGENT_ONLINE, dto.getAgentStatus());
        assertTrue(ctx.commands.toString().contains("\"action\":\"SYNC\""));
        assertFalse(ctx.registry.recentHistory(50).isEmpty());
        assertTrue(ctx.registry.recentHistory(50).stream().anyMatch(
                h -> "REGISTER".equals(h.getType())));
    }

    @Test
    void etatUDPRemplaceLOccupationEtMetAJourDisponibilites() throws Exception {
        Ctx ctx = newCtx(10);
        applyState(ctx, "P001", "P002", "P003");
        ParkingStatusDto dto = ctx.registry.parkingDto("PARKING_01");
        assertEquals(3, dto.getOccupiedPlaces());
        assertEquals(0, dto.getReservedPlaces());
        assertEquals(7, dto.getAvailablePlaces());
        assertEquals(0.3, dto.getOccupancyRate(), 1e-9);
        applyState(ctx, "P004");
        dto = ctx.registry.parkingDto("PARKING_01");
        assertEquals(1, dto.getOccupiedPlaces());
        assertEquals(9, dto.getAvailablePlaces());
        assertEquals(0.1, dto.getOccupancyRate(), 1e-9);
    }

    @Test
    void etatDUneAgentInconnuOuSansIdentifiantEstIgnoreEtHistorise() throws Exception {
        Ctx ctx = newCtx(5);
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("type", Protocol.MSG_STATE);
        msg.put("parkingId", "PARKING_XX");
        msg.put("occupiedIds", List.of("P001"));
        ctx.registry.applyAgentMessage(msg); // parking inconnu: ignore
        ctx.registry.applyAgentMessage(new LinkedHashMap<>()); // sans parkingId: ignore
        ParkingStatusDto dto = ctx.registry.parkingDto("PARKING_01");
        assertTrue(dto.getOccupiedPlaces() >= 0);
        assertTrue(ctx.registry.recentHistory(50).stream().anyMatch(
                h -> "UNKNOWN_AGENT".equals(h.getType())));
    }

    @Test
    void messageBYEPasseLAgentHorsLigneEtLeRetourEnLigneLeRetablit() throws Exception {
        Ctx ctx = newCtx(5);
        Map<String, Object> bye = new LinkedHashMap<>();
        bye.put("type", "BYE");
        bye.put("parkingId", "PARKING_01");
        ctx.registry.applyAgentMessage(bye);
        assertEquals(Protocol.AGENT_OFFLINE, ctx.registry.parkingDto("PARKING_01").getAgentStatus());
        assertTrue(ctx.registry.activeAlerts().stream().anyMatch(
                a -> "AGENT_OFFLINE".equals(a.getAlertType())));
        applyState(ctx, "P001");
        assertEquals(Protocol.AGENT_ONLINE, ctx.registry.parkingDto("PARKING_01").getAgentStatus());
        assertTrue(ctx.registry.activeAlerts().stream().noneMatch(
                a -> "AGENT_OFFLINE".equals(a.getAlertType())));
    }

    @Test
    void retourEnLigneParEvenementTcpLeveAussiLAlerteHorsLigne() throws Exception {
        Ctx ctx = newCtx(5);
        Map<String, Object> bye = new LinkedHashMap<>();
        bye.put("type", "BYE");
        bye.put("parkingId", "PARKING_01");
        ctx.registry.applyAgentMessage(bye);
        assertEquals(Protocol.AGENT_OFFLINE, ctx.registry.parkingDto("PARKING_01").getAgentStatus());

        // Apres une coupure, un evenement TCP peut arriver avant la premiere trame UDP.
        applyEvent(ctx, "MAINTENANCE");
        assertEquals(Protocol.AGENT_ONLINE, ctx.registry.parkingDto("PARKING_01").getAgentStatus());
        assertTrue(ctx.registry.activeAlerts().stream().noneMatch(
                a -> "AGENT_OFFLINE".equals(a.getAlertType())));

        // L'etat UDP suivant ne doit pas annoncer un second retour.
        applyState(ctx, "P001");
        assertEquals(1, ctx.registry.recentHistory(50).stream().filter(
                h -> "AGENT_ONLINE".equals(h.getType())).count());
    }

    @Test
    void detectionInactiviteParTimeoutPuisRetourParEtat() throws Exception {
        Ctx ctx = newCtx(5, 20, 0.8);
        // Le passage OFFLINE depend de l'horloge: on boucle borne plutot que de dormir une fois.
        long deadline = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < deadline
                && !Protocol.AGENT_OFFLINE.equals(ctx.registry.parkingDto("PARKING_01").getAgentStatus())) {
            Thread.sleep(20);
            ctx.registry.detectInactiveAgents();
        }
        assertEquals(Protocol.AGENT_OFFLINE, ctx.registry.parkingDto("PARKING_01").getAgentStatus());
        applyState(ctx, "P001");
        assertEquals(Protocol.AGENT_ONLINE, ctx.registry.parkingDto("PARKING_01").getAgentStatus());
        assertTrue(ctx.registry.recentHistory(50).stream().anyMatch(
                h -> "AGENT_OFFLINE".equals(h.getType())));
        assertTrue(ctx.registry.recentHistory(50).stream().anyMatch(
                h -> "AGENT_ONLINE".equals(h.getType())));
    }

    // ------------------------------------------------------------------
    // Reservations: cohérence, cycle de vie, droits
    // ------------------------------------------------------------------

    @Test
    void reservationAutomatiqueAttribueUnePlaceLibreEtEnvoieLaCommande() throws Exception {
        Ctx ctx = newCtx(10);
        applyState(ctx, "P001");
        ReservationDto r = ctx.registry.reserve("admin", "PARKING_01", null);
        assertNotNull(r.getReservationId());
        assertEquals("PARKING_01", r.getParkingId());
        assertNotNull(r.getPlaceId());
        assertTrue(r.getPlaceId().matches("P\\d{3}"));
        assertEquals("admin", r.getUsername());
        assertEquals(ReservationDto.STATUS_ACTIVE, r.getStatus());
        String cmds = ctx.commands.toString();
        assertTrue(cmds.contains("\"action\":\"RESERVE_PLACE\""));
        assertTrue(cmds.contains("\"placeId\":\"" + r.getPlaceId() + "\""));
        ParkingStatusDto dto = ctx.registry.parkingDto("PARKING_01");
        assertEquals(1, dto.getReservedPlaces());
        assertEquals(1, dto.getOccupiedPlaces());
        assertEquals(8, dto.getAvailablePlaces());
    }

    @Test
    void reservationAutomatiqueRefuseeQuandLeParkingEstPlein() throws Exception {
        Ctx ctx = newCtx(2);
        applyState(ctx, "P001", "P002");
        ParkingServiceException e = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.reserve("admin", "PARKING_01", null));
        assertTrue(e.getMessage().contains("Aucune place disponible"));
    }

    @Test
    void placePreciseInconnueOuDejaPriseRefusee() throws Exception {
        Ctx ctx = newCtx(5);
        applyState(ctx, "P001");
        assertThrows(ParkingServiceException.class,
                () -> ctx.registry.reserve("admin", "PARKING_01", "P999"));
        ReservationDto r = ctx.registry.reserve("admin", "PARKING_01", "P003");
        assertEquals("P003", r.getPlaceId());
        ParkingServiceException e = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.reserve("user1", "PARKING_01", "P003"));
        assertTrue(e.getMessage().contains("deja reservee ou occupee"));
        ParkingServiceException occ = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.reserve("user1", "PARKING_01", "P001"));
        assertTrue(occ.getMessage().contains("deja reservee ou occupee"));
    }

    @Test
    void parkingInconnuOuReservationInconnueRefuses() throws Exception {
        Ctx ctx = newCtx(5);
        assertThrows(ParkingServiceException.class,
                () -> ctx.registry.reserve("admin", "PARKING_XX", null));
        assertThrows(ParkingServiceException.class,
                () -> ctx.registry.reserve("admin", null, null));
        assertThrows(ParkingServiceException.class,
                () -> ctx.registry.cancelReservation("admin", true, "R999"));
        assertThrows(ParkingServiceException.class,
                () -> ctx.registry.cancelReservation("admin", true, null));
    }

    @Test
    void reservationRefuseeQuandLAgentEstHorsLigne() throws Exception {
        Ctx ctx = newCtx(5);
        Map<String, Object> bye = new LinkedHashMap<>();
        bye.put("type", "BYE");
        bye.put("parkingId", "PARKING_01");
        ctx.registry.applyAgentMessage(bye);
        ParkingServiceException e = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.reserve("admin", "PARKING_01", null));
        assertTrue(e.getMessage().contains("agent hors ligne"));
    }

    @Test
    void cycleDeVieActifArriveeDepartEtAnnulation() throws Exception {
        Ctx ctx = newCtx(10);
        ReservationDto complete = ctx.registry.reserve("admin", "PARKING_01", null);
        ctx.registry.confirmArrival("admin", true, complete.getReservationId());
        assertEquals(ReservationDto.STATUS_IN_USE, statusOf(ctx, complete.getReservationId()));
        ctx.registry.releasePlace("admin", true, complete.getReservationId());
        assertEquals(ReservationDto.STATUS_COMPLETED, statusOf(ctx, complete.getReservationId()));

        ReservationDto cancelled = ctx.registry.reserve("user1", "PARKING_01", null);
        ctx.registry.cancelReservation("user1", false, cancelled.getReservationId());
        assertEquals(ReservationDto.STATUS_CANCELLED, statusOf(ctx, cancelled.getReservationId()));

        // Statuts interdits: annuler deux fois, liberer sans arrivee.
        ParkingServiceException twice = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.cancelReservation("admin", true, cancelled.getReservationId()));
        assertTrue(twice.getMessage().contains("active"));
        ReservationDto active = ctx.registry.reserve("admin", "PARKING_01", null);
        ParkingServiceException early = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.releasePlace("admin", true, active.getReservationId()));
        assertTrue(early.getMessage().contains("apres l'arrivee"));
        ParkingServiceException doneTwice = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.confirmArrival("admin", true, complete.getReservationId()));
        assertTrue(doneTwice.getMessage().contains("non active"));
    }

    @Test
    void seulLeProprietaireOuUnAdministrateurAgitSurUneReservation() throws Exception {
        Ctx ctx = newCtx(10);
        ReservationDto adminRes = ctx.registry.reserve("admin", "PARKING_01", null);

        ParkingServiceException cancel = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.cancelReservation("user1", false, adminRes.getReservationId()));
        assertEquals("Cette reservation ne vous appartient pas.", cancel.getMessage());
        ParkingServiceException arrival = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.confirmArrival("user1", false, adminRes.getReservationId()));
        assertEquals("Cette reservation ne vous appartient pas.", arrival.getMessage());
        ParkingServiceException release = assertThrows(ParkingServiceException.class,
                () -> ctx.registry.releasePlace("user1", false, adminRes.getReservationId()));
        assertEquals("Cette reservation ne vous appartient pas.", release.getMessage());
        assertEquals(ReservationDto.STATUS_ACTIVE, adminRes.getStatus());

        // Un administrateur peut agir sur une reservation d'un simple utilisateur.
        ReservationDto userRes = ctx.registry.reserve("user1", "PARKING_01", null);
        ctx.registry.confirmArrival("admin", true, userRes.getReservationId());
        ctx.registry.releasePlace("admin", true, userRes.getReservationId());
        assertEquals(ReservationDto.STATUS_COMPLETED, statusOf(ctx, userRes.getReservationId()));

        // Le proprietaire agit sur sa propre reservation.
        ReservationDto own = ctx.registry.reserve("user1", "PARKING_01", null);
        ctx.registry.cancelReservation("user1", false, own.getReservationId());
        assertEquals(ReservationDto.STATUS_CANCELLED, statusOf(ctx, own.getReservationId()));
    }

    @Test
    void listeDesReservationsFiltreeParUtilisateurOuCompletePourUnAdmin() throws Exception {
        Ctx ctx = newCtx(10);
        ctx.registry.reserve("admin", "PARKING_01", null);
        ctx.registry.reserve("user1", "PARKING_01", null);
        List<ReservationDto> all = ctx.registry.reservationDtos("admin", true);
        List<ReservationDto> own = ctx.registry.reservationDtos("user1", false);
        assertEquals(2, all.size());
        assertEquals(1, own.size());
        assertEquals("user1", own.get(0).getUsername());
    }

    @Test
    void reservationsSimultaneesAttribuentDesPlacesDistinctes() throws Exception {
        Ctx ctx = newCtx(40);
        applyState(ctx);
        int threads = 8;
        List<ReservationDto> results = new CopyOnWriteArrayList<>();
        List<Exception> errors = new CopyOnWriteArrayList<>();
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    start.await();
                    results.add(ctx.registry.reserve("user" + Thread.currentThread().threadId(),
                            "PARKING_01", null));
                } catch (Exception e) {
                    errors.add(e);
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        assertEquals(0, errors.size());
        assertEquals(threads, results.size());
        long distinct = results.stream().map(ReservationDto::getPlaceId).distinct().count();
        assertEquals(threads, distinct);
        ParkingStatusDto dto = ctx.registry.parkingDto("PARKING_01");
        assertEquals(threads, dto.getReservedPlaces());
        assertEquals(40 - threads, dto.getAvailablePlaces());
    }

    @Test
    void placeParticuliereContesteeConcurrentementUnSeulGagnant() throws Exception {
        Ctx ctx = newCtx(10);
        AtomicInteger successes = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        int threads = 6;
        CountDownLatch done = new CountDownLatch(threads);
        for (int i = 0; i < threads; i++) {
            new Thread(() -> {
                try {
                    start.await();
                    ctx.registry.reserve("user" + Thread.currentThread().threadId(),
                            "PARKING_01", "P005");
                    successes.incrementAndGet();
                } catch (Exception expected) {
                    // refus attendu pour tous sauf un
                } finally {
                    done.countDown();
                }
            }).start();
        }
        start.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS));
        assertEquals(1, successes.get());
    }

    // ------------------------------------------------------------------
    // Alertes, historique, recherche, statistiques
    // ------------------------------------------------------------------

    @Test
    void evenementTCPFullPuisAvailablePilotentLAlerteDeParkingComplet() throws Exception {
        Ctx ctx = newCtx(4);
        applyEvent(ctx, Protocol.EVT_FULL);
        assertEquals(1, ctx.registry.activeAlerts().stream()
                .filter(a -> "PARKING_FULL".equals(a.getAlertType()) && a.isActive()).count());
        applyEvent(ctx, Protocol.EVT_FULL); // doublon: aucune seconde alerte active
        assertEquals(1, ctx.registry.activeAlerts().stream()
                .filter(a -> "PARKING_FULL".equals(a.getAlertType()) && a.isActive()).count());
        applyEvent(ctx, Protocol.EVT_AVAILABLE);
        assertTrue(ctx.registry.activeAlerts().stream().noneMatch(
                a -> "PARKING_FULL".equals(a.getAlertType())));
    }

    @Test
    void evaluationDEtatEtEvenementFULLNeCumulentPasDeuxAlertesActives() throws Exception {
        Ctx ctx = newCtx(2);
        applyState(ctx, "P001", "P002"); // etat complet -> PARKING_FULL via evaluateAlerts
        applyEvent(ctx, Protocol.EVT_FULL); // evenement TCP FULL -> correctif anti-doublon
        long actives = ctx.registry.activeAlerts().stream()
                .filter(a -> "PARKING_FULL".equals(a.getAlertType())).count();
        assertEquals(1, actives);
        applyState(ctx, "P001"); // une place se libere -> resolution
        assertTrue(ctx.registry.activeAlerts().stream().noneMatch(
                a -> "PARKING_FULL".equals(a.getAlertType())));
    }

    @Test
    void alerteDeSeuilActiveePuisResolueSelonLOccupation() throws Exception {
        Ctx ctx = newCtx(10, 20000, 0.5);
        applyState(ctx, "P001", "P002", "P003", "P004", "P005");
        assertTrue(ctx.registry.activeAlerts().stream().anyMatch(
                a -> "OCCUPANCY_THRESHOLD".equals(a.getAlertType())));
        applyState(ctx, "P001");
        assertTrue(ctx.registry.activeAlerts().stream().noneMatch(
                a -> "OCCUPANCY_THRESHOLD".equals(a.getAlertType())));
    }

    @Test
    void evenementAnomalieCreeUneAlerteActiveEtHistoriseLesEvenements() throws Exception {
        Ctx ctx = newCtx(5);
        applyEvent(ctx, Protocol.EVT_ANOMALY);
        applyEvent(ctx, Protocol.EVT_MAINTENANCE);
        assertTrue(ctx.registry.activeAlerts().stream().anyMatch(
                a -> "ANOMALY".equals(a.getAlertType())));
        List<HistoryEntryDto> history = ctx.registry.recentHistory(100);
        assertTrue(history.stream().anyMatch(h -> h.getType().startsWith("EVENT_")));
        assertTrue(history.stream().anyMatch(h -> "REGISTER".equals(h.getType())));
    }

    @Test
    void evenementDUnAgentInconnuIgnore() throws Exception {
        Ctx ctx = newCtx(5);
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("type", Protocol.MSG_EVENT);
        msg.put("parkingId", "PARKING_XX");
        msg.put("eventType", Protocol.EVT_FULL);
        ctx.registry.applyAgentEvent(msg, ctx.link);
        assertTrue(ctx.registry.activeAlerts().stream().noneMatch(
                a -> "PARKING_FULL".equals(a.getAlertType())));
    }

    @Test
    void rechercheParIdentifiantVilleEtDisponibilite() throws Exception {
        Ctx ctx = newCtx(6);
        ctx.registry.registerAgent("PARKING_02", "Parking Aeroport", "Aeroport", 6, ctx.link);
        ctx.registry.registerAgent("PARKING_03", "Parking Gare", "Rabat", 3, ctx.link);
        applyState(ctx, "P001");

        assertEquals(1, ctx.registry.search("PARKING_02", "", false).size());
        assertEquals(3, ctx.registry.search("parking", "", false).size()); // identifiants PARKING_01..03
        assertTrue(ctx.registry.search("aeroport", "", false).stream()
                .allMatch(p -> "Aeroport".equals(p.getCity())));
        assertTrue(ctx.registry.search("", "rabat", false).stream()
                .allMatch(p -> p.getParkingId().equals("PARKING_03")));
        assertTrue(ctx.registry.search("", "", true).stream()
                .allMatch(p -> p.getAvailablePlaces() > 0));
        assertTrue(ctx.registry.search(null, null, false).size() >= 3);
        assertTrue(ctx.registry.search("inexistant", "", false).isEmpty());
        assertEquals(3, ctx.registry.parkingDtos().size());
    }

    @Test
    void statistiquesCsvSeparateurPointVirguleEtColonnesDocumentees() throws Exception {
        Ctx ctx = newCtx(4);
        applyState(ctx, "P001", "P002");
        ctx.registry.reserve("admin", "PARKING_01", "P003");
        String csv = ctx.registry.statisticsCsv();
        assertTrue(csv.startsWith("parkingId;name;city;total;occupied;reserved;available;rate;status"));
        assertTrue(csv.contains("PARKING_01;Parking Test;Ville;4;2;1;1;0.50;ONLINE"));
    }

    @Test
    void commandesTCPDeCycleDeVieEmisesVersLAgent() throws Exception {
        Ctx ctx = newCtx(6);
        applyState(ctx, "P001");
        ReservationDto r = ctx.registry.reserve("admin", "PARKING_01", "P004");
        ctx.registry.confirmArrival("admin", true, r.getReservationId());
        ctx.registry.releasePlace("admin", true, r.getReservationId());
        ReservationDto c = ctx.registry.reserve("admin", "PARKING_01", "P005");
        ctx.registry.cancelReservation("admin", true, c.getReservationId());
        String cmds = ctx.commands.toString();
        assertTrue(cmds.contains("\"action\":\"RESERVE_PLACE\""));
        assertTrue(cmds.contains("\"action\":\"OCCUPY_PLACE\""));
        assertTrue(cmds.contains("\"action\":\"FREE_PLACE\""));
        assertTrue(cmds.contains("\"action\":\"CANCEL_PLACE\""));
    }

    @Test
    void reenregistrementDUnAgentEnvoieSYNCAvecLesPlacesReservees() throws Exception {
        Ctx ctx = newCtx(6);
        applyState(ctx, "P001");
        ReservationDto r = ctx.registry.reserve("admin", "PARKING_01", "P003");
        ctx.commands.getBuffer().setLength(0);
        ctx.registry.registerAgent("PARKING_01", "Parking Test", "Ville", 6, ctx.link);
        String cmds = ctx.commands.toString();
        assertTrue(cmds.contains("\"action\":\"SYNC\""));
        assertTrue(cmds.contains("\"reservedPlaces\":[\"" + r.getPlaceId() + "\"]"));
        ParkingStatusDto dto = ctx.registry.parkingDto("PARKING_01");
        assertEquals(Protocol.AGENT_ONLINE, dto.getAgentStatus());
    }

    @Test
    void alertesActivesExposeesCommeDtos() throws Exception {
        Ctx ctx = newCtx(4);
        applyEvent(ctx, Protocol.EVT_ANOMALY);
        List<AlertDto> alerts = ctx.registry.activeAlerts();
        assertEquals(1, alerts.size());
        assertEquals("ANOMALY", alerts.get(0).getAlertType());
        assertEquals("PARKING_01", alerts.get(0).getParkingId());
        assertNotNull(alerts.get(0).getTimestamp());
    }

    @Test
    void parkingsIndependantsPeuventEtreReservesEnParallele() throws Exception {
        ServerConfig config = TestSupport.serverConfig(tempDir, 20000, 0.8);
        ParkingRegistry registry = new ParkingRegistry(config);
        StringWriter s1 = new StringWriter();
        StringWriter s2 = new StringWriter();
        registry.registerAgent("PARKING_01", "A", "V", 4, new PrintWriter(s1, true));
        registry.registerAgent("PARKING_02", "B", "V", 4, new PrintWriter(s2, true));
        ReservationDto r1 = registry.reserve("user1", "PARKING_01", null);
        ReservationDto r2 = registry.reserve("user2", "PARKING_02", null);
        Set<String> ids = Set.of(r1.getReservationId(), r2.getReservationId());
        assertEquals(2, ids.size());
        List<HistoryEntryDto> history = registry.recentHistory(50);
        assertTrue(history.stream().anyMatch(h -> "REGISTER".equals(h.getType())
                && "PARKING_02".equals(h.getParkingId())));
    }

    @Test
    void messageTCPInvalideNeCorromptPasLEtat() throws Exception {
        Ctx ctx = newCtx(5);
        applyState(ctx, "P001");
        // trames volontairement incoherentes: ignorees sans exception
        ctx.registry.applyAgentMessage(message("{\"type\":\"STATE\"}"));
        ctx.registry.applyAgentMessage(message(
                "{\"type\":\"STATE\",\"parkingId\":\"PARKING_01\",\"occupiedIds\":[]}"));
        ParkingStatusDto dto = ctx.registry.parkingDto("PARKING_01");
        assertEquals(0, dto.getOccupiedPlaces());
        assertEquals(5, dto.getAvailablePlaces());
    }
}
