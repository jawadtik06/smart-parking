package com.parking.server;

import com.parking.common.dto.AlertDto;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests du tableau d'alertes, notamment la correction documentee des doublons. */
class AlertBoardTest {

    @Test
    void raiseNeCumulePasDeuxAlertesActivesDuMemeTypePourUnMemeParking() {
        AlertBoard board = new AlertBoard();
        board.raise("PARKING_FULL", "PARKING_01", "premiere");
        board.raise("PARKING_FULL", "PARKING_01", "doublon");
        long actives = board.activeAlerts().stream()
                .filter(a -> "PARKING_FULL".equals(a.getAlertType()))
                .filter(AlertDto::isActive)
                .count();
        assertEquals(1, actives, "une seule alerte active doit exister par type et parking");
        assertEquals("premiere", board.activeAlerts().get(0).getMessage());
    }

    @Test
    void raiseDistinctParTypeOuParParking() {
        AlertBoard board = new AlertBoard();
        board.raise("PARKING_FULL", "PARKING_01", "p1");
        board.raise("PARKING_FULL", "PARKING_02", "p2");
        board.raise("OCCUPANCY_THRESHOLD", "PARKING_01", "seuil");
        assertEquals(3, board.activeAlerts().size());
    }

    @Test
    void resolveFermeLaDerniereAlerteActiveEtPermetUneNouvelle() {
        AlertBoard board = new AlertBoard();
        board.raise("AGENT_OFFLINE", "PARKING_03", "hors ligne");
        board.resolve("AGENT_OFFLINE", "PARKING_03");
        assertTrue(board.activeAlerts().isEmpty());
        board.raise("AGENT_OFFLINE", "PARKING_03", "encore hors ligne");
        assertEquals(1, board.activeAlerts().size());
        assertTrue(board.activeAlerts().get(0).isActive());
    }

    @Test
    void resolveSansAlerteActiveNeFaitRien() {
        AlertBoard board = new AlertBoard();
        board.resolve("AGENT_OFFLINE", "PARKING_01");
        assertTrue(board.activeAlerts().isEmpty());
    }

    @Test
    void entreesInactivesRestentConsultablesSansApparaitreActives() {
        AlertBoard board = new AlertBoard();
        board.add("AGENT_ONLINE", "PARKING_01", "information", false);
        board.raise("ANOMALY", "PARKING_01", "capteur");
        assertTrue(board.activeAlerts().stream().noneMatch(a -> "AGENT_ONLINE".equals(a.getAlertType())));
        assertTrue(board.activeAlerts().stream().anyMatch(a -> "ANOMALY".equals(a.getAlertType())));
        assertEquals(2, board.recent(10).size());
        assertTrue(board.recent(1).get(0).getAlertType().equals("ANOMALY"));
    }

    @Test
    void historiqueBorneMAXAlertes() {
        AlertBoard board = new AlertBoard();
        for (int i = 0; i < 400; i++) {
            board.add("AGENT_ONLINE", "PARKING_" + i, "info " + i, false);
        }
        assertEquals(300, board.recent(1000).size());
    }

    @Test
    void alerteSansCibleNeProvoquePasDErreur() {
        AlertBoard board = new AlertBoard();
        board.raise(null, null, "sans cible");
        board.raise("PARKING_FULL", "PARKING_01", "cible");
        assertEquals(2, board.activeAlerts().size());
        List<AlertDto> recent = board.recent(5);
        assertFalse(recent.isEmpty());
    }
}
