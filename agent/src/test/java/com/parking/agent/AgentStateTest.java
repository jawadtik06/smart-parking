package com.parking.agent;

import com.parking.common.Json;
import com.parking.common.Protocol;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de l'etat local de l'agent: places, commandes du serveur, indicateurs
 * et trame d'etat UDP. Configuration deterministe (probabilites nulles).
 */
class AgentStateTest {

    @TempDir
    Path tempDir;

    private AgentState state(int totalPlaces) throws IOException {
        return new AgentState(AgentTestSupport.deterministic(tempDir, totalPlaces, null, 0, 0));
    }

    @Test
    void placesNumeroteesEtOccupationInitialeCoherente() throws Exception {
        AgentState s = state(10);
        List<String> ids = s.placeIds();
        assertEquals(10, ids.size());
        assertEquals("P001", ids.get(0));
        assertEquals("P010", ids.get(9));
        assertEquals(4, s.occupiedCount()); // 40 % de 10 places au demarrage
        assertEquals(0, s.reservedCount());
        assertEquals(6, s.availableCount());
        assertTrue(s.isCommunicationEnabled());
        assertEquals("P001", s.lastAnomalyPlace()); // valeur par defaut documentee
        List<String> occupied = s.occupiedIds();
        assertEquals(4, occupied.size());
        assertTrue(ids.containsAll(occupied));
        assertTrue(occupied.equals(occupied.stream().sorted().toList()));
    }

    @Test
    void pasDeMutationSansProbabilites() throws Exception {
        AgentState s = state(6);
        int before = s.occupiedCount();
        for (int i = 0; i < 20; i++) {
            s.simulateStep();
        }
        assertEquals(before, s.occupiedCount());
        assertNull(s.pollEvent()); // ni anomaly (prob 0) ni maintenance (0) ni bascule FULL
    }

    @Test
    void commandesDuServeurPilotentLesPlaces() throws Exception {
        AgentState s = state(6);
        int occupiedBefore = s.occupiedCount(); // 40 % des places au demarrage (tronque)
        s.applyServerCommand(Protocol.CMD_RESERVE_PLACE, "P005", null);
        assertEquals(1, s.reservedCount());
        assertEquals(6 - s.occupiedCount() - s.reservedCount(), s.availableCount()); // invariant documente
        int occupiedWithReserve = s.occupiedCount();

        s.applyServerCommand(Protocol.CMD_OCCUPY_PLACE, "P005", null);
        assertEquals(0, s.reservedCount());
        assertEquals(occupiedWithReserve + 1, s.occupiedCount());
        assertTrue(s.occupiedIds().contains("P005"));

        s.applyServerCommand(Protocol.CMD_FREE_PLACE, "P005", null);
        assertFalse(s.occupiedIds().contains("P005"));
        assertEquals(occupiedWithReserve, s.occupiedCount());

        s.applyServerCommand(Protocol.CMD_CANCEL_PLACE, "P005", null);
        assertEquals(0, s.reservedCount());

        s.applyServerCommand("COMMANDE_INCONNUE", "P005", null); // ignoree proprement
        assertEquals(occupiedWithReserve, s.occupiedCount());
        assertTrue(occupiedWithReserve <= occupiedBefore + 1);
    }

    @Test
    void syncRemplaceLesPlacesGereesParLeServeur() throws Exception {
        AgentState s = state(6);
        s.applyServerCommand(Protocol.CMD_RESERVE_PLACE, "P005", null);
        s.applyServerCommand(Protocol.CMD_SYNC, null, List.of("P003", "P004"));
        assertEquals(2, s.reservedCount());
        s.applyServerCommand(Protocol.CMD_SYNC, null, null);
        assertEquals(0, s.reservedCount());
        s.applyServerCommand(Protocol.CMD_SYNC, null, List.of());
        assertEquals(0, s.reservedCount());
    }

    @Test
    void trameDEtatUDPCompletEtAnalyzable() throws Exception {
        AgentState s = state(8);
        s.applyServerCommand(Protocol.CMD_RESERVE_PLACE, "P006", null);
        s.applyServerCommand(Protocol.CMD_OCCUPY_PLACE, "P006", null);
        String json = s.buildStateJson();
        Map<String, Object> parsed = Json.parseObject(json);
        assertEquals(Protocol.MSG_STATE, parsed.get("type"));
        assertEquals("PARKING_01", parsed.get("parkingId"));
        assertEquals(8, ((Number) parsed.get("totalPlaces")).intValue());
        assertEquals(s.occupiedCount(), ((Number) parsed.get("occupiedPlaces")).intValue());
        assertEquals(s.reservedCount(), ((Number) parsed.get("reservedPlaces")).intValue());
        assertEquals(s.availableCount(), ((Number) parsed.get("availablePlaces")).intValue());
        assertNotNull(parsed.get("timestamp"));
        List<?> occupiedIds = (List<?>) parsed.get("occupiedIds");
        assertEquals(s.occupiedCount(), occupiedIds.size());
        assertTrue(occupiedIds.contains("P006"));
    }

    @Test
    void evenementsFULLPuisAVAILABLEEmisUneSeuleFois() throws Exception {
        AgentState s = state(2); // aucune place occupee au depart (40 % de 2 = 0)
        assertEquals(0, s.occupiedCount());
        assertNull(s.pollEvent());

        s.applyServerCommand(Protocol.CMD_RESERVE_PLACE, "P001", null);
        s.applyServerCommand(Protocol.CMD_RESERVE_PLACE, "P002", null);
        assertEquals(Protocol.EVT_FULL, s.pollEvent());
        assertNull(s.pollEvent()); // pas de repetition tant que le parking reste complet

        s.applyServerCommand(Protocol.CMD_CANCEL_PLACE, "P002", null);
        assertEquals(Protocol.EVT_AVAILABLE, s.pollEvent());
        assertNull(s.pollEvent());
    }

    @Test
    void coupureSimuleeBasculeLeDrapeauDeCommunication() throws Exception {
        AgentState s = state(4);
        s.setCommunicationEnabled(false);
        assertFalse(s.isCommunicationEnabled());
        s.setCommunicationEnabled(true);
        assertTrue(s.isCommunicationEnabled());
    }

    @Test
    void maintenanceDesactiveeNEmetRien() throws Exception {
        AgentState s = new AgentState(AgentTestSupport.deterministic(tempDir, 4, null, 0, 0));
        assertNull(s.pollEvent()); // maintenance desactivee (0 ms) : rien a emettre
        s.noteMaintenanceSent();
        assertNull(s.pollEvent());
    }
}
