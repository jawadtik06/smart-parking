package com.parking.server;

import com.parking.common.dto.HistoryEntryDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests de l'historique: ordre, plafond memoire, CSV et journal fichier. */
class HistoryLogTest {

    @TempDir
    Path tempDir;

    @Test
    void ajoutsHorodatesEtOrdreRecentDAbord() throws Exception {
        Path file = Files.createTempFile(tempDir, "history-", ".log");
        HistoryLog log = new HistoryLog(file.toString());
        log.add("REGISTER", "PARKING_01", "SYSTEM", "premier");
        log.add("RESERVATION", "PARKING_01", "admin", "deuxieme");
        log.add("ARRIVAL", "PARKING_01", "admin", "troisieme");
        List<HistoryEntryDto> recent = log.recent(10);
        assertEquals(3, recent.size());
        assertEquals("ARRIVAL", recent.get(0).getType());
        assertEquals("RESERVATION", recent.get(1).getType());
        assertEquals("REGISTER", recent.get(2).getType());
        assertEquals(2, log.recent(2).size());
        assertEquals("ARRIVAL", log.recent(1).get(0).getType());
        assertEquals(0, log.recent(0).size()); // limite 0: aucune entree (le registre applique le defaut 200)
    }

    @Test
    void limiteMemoireDe5000Entrees() throws Exception {
        Path file = Files.createTempFile(tempDir, "history-", ".log");
        HistoryLog log = new HistoryLog(file.toString());
        for (int i = 0; i < 5002; i++) {
            log.add("BULK", "PARKING_01", "SYSTEM", "entree " + i);
        }
        assertEquals(5000, log.recent(10000).size());
        assertEquals("entree 5001", log.recent(1).get(0).getDetails());
    }

    @Test
    void journalFichierEtCsvSeparateurPointVirgule() throws Exception {
        Path file = Files.createTempFile(tempDir, "history-", ".log");
        HistoryLog log = new HistoryLog(file.toString());
        log.add("REGISTER", "PARKING_01", "SYSTEM", "agent enregistre");
        log.add("DEPARTURE", "PARKING_01", "admin", "place liberee; fin");
        String csv = log.toCsv();
        assertTrue(csv.startsWith("timestamp;type;parkingId;actor;details"));
        assertTrue(csv.contains("REGISTER"));
        assertTrue(csv.contains("DEPARTURE"));
        // Les details contenant un point-virgule restent encadres par des guillemets.
        assertTrue(csv.contains("\"place liberee; fin\""));
        String disk = Files.readString(file);
        assertTrue(disk.contains("REGISTER | PARKING_01 | SYSTEM | agent enregistre"));
        assertTrue(disk.contains("DEPARTURE"));
    }

    @Test
    void repertoireParentCreAutomatiquement() throws Exception {
        Path nested = tempDir.resolve("sous/dossier/history.log");
        HistoryLog log = new HistoryLog(nested.toString());
        log.add("REGISTER", "PARKING_02", "SYSTEM", "ok");
        assertTrue(Files.exists(nested));
    }
}
