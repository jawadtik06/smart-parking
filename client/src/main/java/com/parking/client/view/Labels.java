package com.parking.client.view;

import com.parking.common.dto.AlertDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Vocabulaire de l'interface: traduit les codes du protocole en francais et met
 * en forme dates et quantites. Un code inconnu est affiche tel quel, afin qu'un
 * nouvel evenement du serveur reste visible.
 */
final class Labels {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.FRENCH);

    /** "Agent PARKING_03 indisponible (aucun message depuis plus de 20 s)". */
    private static final Pattern OFFLINE_REASON = Pattern.compile("Agent \\S+ indisponible \\((.+)\\)");

    private Labels() {
    }

    static String reservationStatus(String status) {
        return switch (String.valueOf(status)) {
            case ReservationDto.STATUS_ACTIVE -> "Réservée";
            case ReservationDto.STATUS_IN_USE -> "Sur place";
            case ReservationDto.STATUS_COMPLETED -> "Terminée";
            case ReservationDto.STATUS_CANCELLED -> "Annulée";
            default -> String.valueOf(status);
        };
    }

    static String alert(String type) {
        return switch (String.valueOf(type)) {
            case "OCCUPANCY_THRESHOLD" -> "Seuil d'occupation dépassé";
            case "PARKING_FULL" -> "Complet";
            case "AGENT_OFFLINE" -> "Agent hors ligne";
            case "AGENT_ONLINE" -> "Agent en ligne";
            case "ANOMALY" -> "Anomalie de capteur";
            default -> String.valueOf(type);
        };
    }

    /**
     * Precision affichee apres le type d'alerte, sans repeter ce que celui-ci dit deja.
     * Un message de forme inconnue est affiche tel quel.
     */
    static String alertMessage(AlertDto alert) {
        String m = alert.getMessage() == null ? "" : alert.getMessage().strip();
        return switch (String.valueOf(alert.getAlertType())) {
            case "PARKING_FULL" -> "Aucune place disponible";
            case "OCCUPANCY_THRESHOLD" ->
                    m.replace("Taux d'occupation", "Taux de").replace(">= seuil", "pour un seuil de");
            case "ANOMALY" -> m.replaceFirst("^(Anomalie: )?Anomalie capteur sur la place ", "Place ");
            case "AGENT_OFFLINE" -> {
                Matcher reason = OFFLINE_REASON.matcher(m);
                yield reason.matches() ? capitalize(reason.group(1)) : m;
            }
            default -> m;
        };
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.FRENCH) + s.substring(1);
    }

    static String event(String type) {
        return switch (String.valueOf(type)) {
            case "REGISTER" -> "Agent enregistré";
            case "AGENT_ONLINE" -> "Agent en ligne";
            case "AGENT_OFFLINE" -> "Agent hors ligne";
            case "UNKNOWN_AGENT" -> "Agent inconnu";
            case "RESERVATION" -> "Réservation";
            case "ARRIVAL" -> "Arrivée";
            case "DEPARTURE" -> "Départ";
            case "CANCELLATION" -> "Annulation";
            case "ALERT" -> "Alerte";
            case "ALERT_RESOLVED" -> "Fin d'alerte";
            case "EVENT_FULL" -> "Parking complet";
            case "EVENT_AVAILABLE" -> "Place libérée";
            case "EVENT_ANOMALY" -> "Anomalie de capteur";
            case "EVENT_MAINTENANCE" -> "Maintenance";
            default -> String.valueOf(type);
        };
    }

    static String actor(String actor) {
        return switch (String.valueOf(actor)) {
            case "SYSTEM" -> "Système";
            case "AGENT" -> "Agent";
            default -> String.valueOf(actor);
        };
    }

    static String role(String role) {
        return UserInfo.ROLE_ADMIN.equals(role) ? "Administrateur" : "Utilisateur";
    }

    /** Heure seule pour aujourd'hui, jour et heure sinon; texte d'origine s'il n'est pas une date ISO. */
    static String time(String iso) {
        return time(iso, LocalDate.now());
    }

    static String time(String iso, LocalDate today) {
        if (iso == null || iso.isBlank()) {
            return "-";
        }
        try {
            LocalDateTime t = LocalDateTime.parse(iso);
            return t.format(t.toLocalDate().equals(today) ? TIME : DAY_TIME);
        } catch (DateTimeParseException e) {
            return iso;
        }
    }

    /** Accord francais: le singulier vaut pour 0 et 1. */
    static String count(int n, String singular, String plural) {
        return n + " " + (n < 2 ? singular : plural);
    }

    static String percent(double rate) {
        return Math.round(rate * 100) + "\u00A0%";
    }
}
