package com.parking.client.view;

import com.parking.common.dto.AlertDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests du vocabulaire de l'interface: codes traduits, dates et accords. */
class LabelsTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);

    private static String message(String type, String text) {
        return Labels.alertMessage(new AlertDto("t", type, "PARKING_03", text, true));
    }

    @Test
    void codesConnusTraduitsEtCodesInconnusConserves() {
        assertEquals("Réservée", Labels.reservationStatus("ACTIVE"));
        assertEquals("Sur place", Labels.reservationStatus("IN_USE"));
        assertEquals("Arrivée", Labels.event("ARRIVAL"));
        assertEquals("Agent hors ligne", Labels.alert("AGENT_OFFLINE"));
        assertEquals("NOUVEAU_CODE", Labels.event("NOUVEAU_CODE"));
        assertEquals("NOUVEAU_CODE", Labels.alert("NOUVEAU_CODE"));
        assertEquals("admin", Labels.actor("admin"));
    }

    @Test
    void heureSeuleAujourdhuiEtJourSinon() {
        assertEquals("12:51:25", Labels.time("2026-12-29T12:51:25.420848826", TODAY));
        assertEquals("28 déc. 23:59", Labels.time("2026-12-28T23:59:01", TODAY));
    }

    @Test
    void horodatageIllisibleAfficheTelQuel() {
        assertEquals("jamais", Labels.time("jamais", TODAY));
        assertEquals("-", Labels.time(null, TODAY));
        assertEquals("-", Labels.time(" ", TODAY));
    }

    @Test
    void accordAuSingulierPourZeroEtUn() {
        assertEquals("0 place libre", Labels.count(0, "place libre", "places libres"));
        assertEquals("1 place libre", Labels.count(1, "place libre", "places libres"));
        assertEquals("2 places libres", Labels.count(2, "place libre", "places libres"));
    }

    @Test
    void messagesDAlerteSansRepetitionDuType() {
        assertEquals("Place P006", message("ANOMALY", "Anomalie: Anomalie capteur sur la place P006"));
        assertEquals("Aucun message depuis plus de 20 s", message("AGENT_OFFLINE",
                "Agent PARKING_03 indisponible (aucun message depuis plus de 20 s)"));
        assertEquals("Taux de 83% pour un seuil de 80%", message("OCCUPANCY_THRESHOLD",
                "Taux d'occupation 83% >= seuil 80%"));
        assertEquals("Forme inattendue", message("AGENT_OFFLINE", "Forme inattendue"));
        assertEquals("", message("ANOMALY", null));
    }
}
