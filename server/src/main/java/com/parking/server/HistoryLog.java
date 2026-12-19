package com.parking.server;

import com.parking.common.dto.HistoryEntryDto;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Historique des operations et evenements, tenu en memoire et ajoute a un fichier log. */
public final class HistoryLog {

    private static final DateTimeFormatter TS = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final int MAX_ENTRIES = 5000;

    private final Deque<HistoryEntryDto> entries = new ArrayDeque<>();
    private final Path file;

    public HistoryLog(String filePath) {
        this.file = Path.of(filePath);
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
        } catch (IOException ignored) {
        }
    }

    public synchronized void add(String type, String parkingId, String actor, String details) {
        HistoryEntryDto dto = new HistoryEntryDto(LocalDateTime.now().format(TS), type, parkingId, actor, details);
        entries.addLast(dto);
        while (entries.size() > MAX_ENTRIES) {
            entries.removeFirst();
        }
        appendToFile(dto);
    }

    public synchronized List<HistoryEntryDto> recent(int limit) {
        List<HistoryEntryDto> out = new ArrayList<>();
        var it = entries.descendingIterator();
        while (it.hasNext() && out.size() < limit) {
            out.add(it.next());
        }
        return out;
    }

    public synchronized String toCsv() {
        StringBuilder sb = new StringBuilder("timestamp;type;parkingId;actor;details\r\n");
        for (HistoryEntryDto e : entries) {
            sb.append(csv(e.getTimestamp())).append(';')
                    .append(csv(e.getType())).append(';')
                    .append(csv(e.getParkingId())).append(';')
                    .append(csv(e.getActor())).append(';')
                    .append(csv(e.getDetails())).append("\r\n");
        }
        return sb.toString();
    }

    private static String csv(String v) {
        return "\"" + (v == null ? "" : v.replace("\"", "'")) + "\"";
    }

    private void appendToFile(HistoryEntryDto dto) {
        try {
            Files.writeString(file,
                    String.format("%s | %s | %s | %s | %s%n",
                            dto.getTimestamp(), dto.getType(), dto.getParkingId(), dto.getActor(), dto.getDetails()),
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // l'historique reste consultable en memoire
        }
    }
}
