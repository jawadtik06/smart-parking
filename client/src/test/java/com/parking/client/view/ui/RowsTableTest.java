package com.parking.client.view.ui;

import com.parking.client.view.ui.RowsTable.Column;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Tests du tableau partage: la selection et le tri survivent aux rafraichissements. */
class RowsTableTest {

    private record Item(String id, String state) {
    }

    private static RowsTable<Item> table() {
        return new RowsTable<>(Item::id,
                new Column<Item>("Id", 80, Item::id)
                        .orderBy(i -> Integer.parseInt(i.id().substring(1))),
                new Column<>("Etat", 80, Item::state));
    }

    @Test
    void selectionSuitLaLigneQuandLOrdreChange() {
        RowsTable<Item> table = table();
        table.setRows(List.of(new Item("R1", "a"), new Item("R2", "a")));
        table.select("R1");
        AtomicInteger notified = new AtomicInteger();
        table.onSelection(notified::incrementAndGet);

        table.setRows(List.of(new Item("R3", "a"), new Item("R2", "a"), new Item("R1", "b")));

        assertEquals(new Item("R1", "b"), table.selected());
        assertEquals(0, notified.get(), "un rafraichissement n'est pas une action de l'utilisateur");
    }

    @Test
    void selectionVideeQuandLaLigneDisparait() {
        RowsTable<Item> table = table();
        table.setRows(List.of(new Item("R1", "a")));
        table.select("R1");
        table.setRows(List.of(new Item("R2", "a")));
        assertNull(table.selected());
    }

    @Test
    void triSurLaCleEtNonSurLeTexte() {
        RowsTable<Item> table = table();
        table.getRowSorter().toggleSortOrder(0);
        table.setRows(List.of(new Item("R10", "a"), new Item("R2", "a"), new Item("R1", "a")));
        assertEquals(new Item("R1", "a"), table.getValueAt(0, 0));
        assertEquals(new Item("R2", "a"), table.getValueAt(1, 0));
        assertEquals(new Item("R10", "a"), table.getValueAt(2, 0));
    }

    @Test
    void troisiemeClicRevientALOrdreDOrigine() {
        RowsTable<Item> table = table();
        table.setRows(List.of(new Item("R10", "a"), new Item("R2", "a")));
        table.getRowSorter().toggleSortOrder(0);
        table.getRowSorter().toggleSortOrder(0);
        table.getRowSorter().toggleSortOrder(0);
        assertEquals(new Item("R10", "a"), table.getValueAt(0, 0));
    }
}
