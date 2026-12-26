package com.parking.client.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Tests de la normalisation des identifiants de places saisies par l'utilisateur. */
class ReservationsPanelNormalizeTest {

    @Test
    void formatsAcceptesNormalisesVersPnnn() {
        assertEquals("P005", ReservationsPanel.normalizePlace("P005"));
        assertEquals("P005", ReservationsPanel.normalizePlace("p5"));
        assertEquals("P005", ReservationsPanel.normalizePlace("5"));
        assertEquals("P005", ReservationsPanel.normalizePlace("  place 5  "));
        assertEquals("P005", ReservationsPanel.normalizePlace("P-5"));
        assertEquals("P012", ReservationsPanel.normalizePlace("P12"));
        assertEquals("P123", ReservationsPanel.normalizePlace("123"));
    }

    @Test
    void saisiesVidesOuBlanchesRejetees() {
        assertNull(ReservationsPanel.normalizePlace(null));
        assertNull(ReservationsPanel.normalizePlace(""));
        assertNull(ReservationsPanel.normalizePlace("   "));
    }

    @Test
    void saisiesNonNumeriquesTransmisesPourRefusServeur() {
        // Le serveur reste l'autorite finale: une saisie incoherente n'est pas
        // refusee localement, elle est normalisee puis verifiee cote serveur.
        assertEquals("ABC", ReservationsPanel.normalizePlace("abc"));
        assertEquals("P12X", ReservationsPanel.normalizePlace("p12x"));
    }

    @Test
    void nombresTropGrandsNeProvoquentPasDErreur() {
        String normalized = ReservationsPanel.normalizePlace("P99999999999999999999");
        assertNullOrNotEmpty(normalized);
    }

    private static void assertNullOrNotEmpty(String value) {
        if (value == null) {
            assertNull(value);
        } else {
            assertEquals(true, !value.isEmpty());
        }
    }
}
