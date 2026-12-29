package com.parking.client.view.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests de l'echelle commune des jauges du panneau. */
class BayTest {

    @Test
    void lePlusGrandParkingTientDansLaLargeur() {
        for (int total : new int[]{1, 12, 60, 85, 200, 420, 5000}) {
            assertTrue(Bay.unit(total, 430) * total <= 430, "debordement pour " + total + " places");
        }
    }

    @Test
    void largeurDePlaceEntiereEtPlafonnee() {
        assertEquals(11f, Bay.unit(12, 430));
        assertEquals(7f, Bay.unit(60, 430));
        assertEquals(11f, Bay.unit(0, 430));
    }
}
