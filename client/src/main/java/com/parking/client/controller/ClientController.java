package com.parking.client.controller;

import com.parking.client.ServiceLocator;
import com.parking.client.UserMessage;
import com.parking.client.model.ClientModel;
import com.parking.common.ParkingServiceException;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;
import com.parking.common.remote.ParkingService;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Controleur MVC: encapsule tous les appels RMI (executes hors du thread EDT
 * via SwingWorker) et met a jour le modele.
 *
 * Points cles:
 * - connect() est appelee hors EDT (depuis ClientMain avant invokeLater).
 * - refreshAll() est coalesce: un seul SwingWorker tourne a la fois. Apres une
 *   action ou un changement de filtre, un rafraichissement est remis en file
 *   s'il y en a deja un en cours: son resultat serait perime.
 * - Les filtres de recherche actifs sont memorises et reappliques
 *   automatiquement a chaque cycle de rafraichissement.
 * - Une exception "Session invalide" detectee pendant un rafraichissement
 *   efface la session dans le modele; MainFrame affiche alors un dialogue
 *   de reconnexion.
 */
public final class ClientController {

    /** Receptacle unique des notifications d'actions (succes/echec) affichees par la fenetre. */
    public interface ActionNotifier {
        void onAction(boolean success, String message);
    }

    /** Callback declenche quand la session expire (token invalide cote serveur). */
    public interface SessionExpiredHandler {
        void onSessionExpired();
    }

    private final ClientModel model;
    private final String host;
    private final int port;
    private final AtomicBoolean refreshRunning = new AtomicBoolean(false);
    private final AtomicBoolean refreshQueued = new AtomicBoolean(false);
    private ParkingService service;
    private volatile String lastLoginError = "";
    private volatile boolean lastLoginNetworkError;
    private volatile ActionNotifier notifier = (ok, msg) -> { };
    private volatile SessionExpiredHandler expiredHandler = () -> { };

    // Filtres de recherche actifs (null = aucun filtre, rafraichissement complet)
    private volatile String activeQuery = null;
    private volatile String activeCity = null;
    private volatile boolean activeOnlyAvailable = false;

    public ClientController(ClientModel model, String host, int port) {
        this.model = model;
        this.host = host;
        this.port = port;
    }

    /**
     * Constructeur reserve aux tests unitaires: le service est injecte
     * directement, sans resolution RMI ni reseau.
     */
    ClientController(ClientModel model, ParkingService service) {
        this.model = model;
        this.host = "localhost";
        this.port = 1099;
        this.service = service;
    }

    public ClientModel getModel() {
        return model;
    }

    public void setActionNotifier(ActionNotifier notifier) {
        this.notifier = notifier == null ? (ok, msg) -> { } : notifier;
    }

    public void setSessionExpiredHandler(SessionExpiredHandler handler) {
        this.expiredHandler = handler == null ? () -> { } : handler;
    }

    /**
     * Localise le service RMI. Doit etre appele hors du thread EDT
     * (operation bloquante: appel reseau).
     */
    public void connect() throws Exception {
        this.service = ServiceLocator.lookup(host, port);
    }

    public String getLastLoginError() {
        return lastLoginError;
    }

    /** Vrai si le dernier echec de login vient du reseau (serveur coupe). */
    public boolean isLastLoginNetworkError() {
        return lastLoginNetworkError;
    }

    /** Authentifie l'utilisateur. Appele depuis un SwingWorker (hors EDT). */
    public boolean login(String username, char[] password) {
        try {
            UserInfo info = service.login(username, new String(password));
            java.util.Arrays.fill(password, '\0');
            lastLoginError = "";
            lastLoginNetworkError = false;
            model.setUserInfo(info);
            refreshAll();
            return true;
        } catch (Exception e) {
            // Detail technique en console uniquement; l'UI n'affiche que la traduction.
            System.err.println("Echec de login: " + e);
            lastLoginError = UserMessage.describe(e);
            lastLoginNetworkError = UserMessage.isConnectivity(e);
            model.fireStatus("Échec de connexion\u00A0: " + lastLoginError, false);
            return false;
        }
    }

    /**
     * Rafraichit toutes les donnees (ou reapplique le filtre actif).
     * Les appels concurrents sont ignores.
     */
    public void refreshAll() {
        if (model.getUserInfo() == null || !refreshRunning.compareAndSet(false, true)) {
            return;
        }
        final String query = activeQuery;
        final String city = activeCity;
        final boolean onlyAvail = activeOnlyAvailable;
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                try {
                    String token = model.getUserInfo().getToken();
                    if (query != null || city != null || onlyAvail) {
                        // Reapplication du filtre actif
                        model.setParkings(service.searchParkings(token, query, city, onlyAvail));
                    } else {
                        model.setParkings(service.getParkings(token));
                    }
                    model.setReservations(service.getReservations(token));
                    model.setHistory(service.getHistory(token, 200));
                    model.setAlerts(service.getActiveAlerts(token));
                    model.setLastRefresh(java.time.LocalTime.now());
                    model.fireStatus("Données à jour", true);
                } catch (Exception e) {
                    handleRefreshError(e);
                }
                return null;
            }

            @Override
            protected void done() {
                refreshRunning.set(false);
                model.fire();
                if (refreshQueued.getAndSet(false)) {
                    refreshAll();
                }
            }
        }.execute();
    }

    /** Rafraichit maintenant, ou des la fin du rafraichissement en cours. */
    private void refreshAfterChange() {
        // La demande est posee avant de lire l'etat: done() ou cette methode la voit toujours.
        refreshQueued.set(true);
        if (!refreshRunning.get() && refreshQueued.getAndSet(false)) {
            refreshAll();
        }
    }

    /**
     * Lance une recherche filtree et memorise les criteres pour les cycles
     * de rafraichissement suivants.
     */
    public void search(String query, String city, boolean onlyAvailable) {
        activeQuery = (query == null || query.isBlank()) ? null : query.trim();
        activeCity = (city == null || city.isBlank()) ? null : city.trim();
        activeOnlyAvailable = onlyAvailable;
        refreshAfterChange();
    }

    /** Reinitialise les filtres et rafraichit la liste complete. */
    public void clearSearch() {
        activeQuery = null;
        activeCity = null;
        activeOnlyAvailable = false;
        refreshAfterChange();
    }

    public void reserve(String parkingId) {
        async(() -> {
            ReservationDto r = service.reservePlace(model.getUserInfo().getToken(), parkingId);
            return reserved(r);
        });
    }

    public void reserveSpecificPlace(String parkingId, String placeId) {
        async(() -> {
            ReservationDto r = service.reserveSpecificPlace(
                    model.getUserInfo().getToken(), parkingId, placeId);
            return reserved(r);
        });
    }

    private String reserved(ReservationDto r) {
        return "Place " + r.getPlaceId() + " réservée (" + model.parkingName(r.getParkingId()) + ")";
    }

    public void cancelReservation(ReservationDto r) {
        async(() -> {
            service.cancelReservation(model.getUserInfo().getToken(), r.getReservationId());
            return "Réservation de la place " + r.getPlaceId() + " annulée";
        });
    }

    public void confirmArrival(ReservationDto r) {
        async(() -> {
            service.confirmArrival(model.getUserInfo().getToken(), r.getReservationId());
            return "Arrivée confirmée, place " + r.getPlaceId();
        });
    }

    public void releasePlace(ReservationDto r) {
        async(() -> {
            service.releasePlace(model.getUserInfo().getToken(), r.getReservationId());
            return "Place " + r.getPlaceId() + " libérée";
        });
    }

    public void exportCsv(File file, boolean statistics) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                try {
                    String token = model.getUserInfo().getToken();
                    String csv = statistics ? service.exportStatisticsCsv(token)
                            : service.exportHistoryCsv(token);
                    Files.writeString(file.toPath(), csv, StandardCharsets.UTF_8);
                    String msg = "Export enregistré\u00A0: " + file.getAbsolutePath();
                    notifyAction(true, msg);
                    model.fireStatus(msg, true);
                } catch (Exception e) {
                    System.err.println("Echec d'export CSV: " + e);
                    String msg = "L'export a échoué\u00A0: " + safeMessage(e);
                    notifyAction(false, msg);
                    model.fireStatus(msg, !UserMessage.isConnectivity(e));
                }
                return null;
            }

            @Override
            protected void done() {
                model.fire();
            }
        }.execute();
    }

    // ------------------------------------------------------------------
    // Internes
    // ------------------------------------------------------------------

    private interface RemoteCall {
        String call() throws Exception;
    }

    private void async(RemoteCall call) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                boolean success;
                boolean connected = true;
                String message;
                try {
                    message = call.call();
                    success = true;
                } catch (Exception e) {
                    // Detail technique reserve a la console; l'utilisateur voit une traduction.
                    System.err.println("Echec d'action: " + e);
                    if (isSessionExpired(e)) {
                        SwingUtilities.invokeLater(() -> {
                            model.clearSession();
                            expiredHandler.onSessionExpired();
                        });
                        return null;
                    }
                    message = safeMessage(e);
                    success = false;
                    // Un refus du serveur (place deja prise) n'est pas une panne de liaison.
                    connected = !UserMessage.isConnectivity(e);
                }
                notifyAction(success, message);
                model.fireStatus(message, connected);
                return null;
            }

            @Override
            protected void done() {
                refreshAfterChange();
            }
        }.execute();
    }

    private void handleRefreshError(Exception e) {
        System.err.println("Echec de rafraichissement: " + e);
        // Session invalide (token perdu) ou transport RMI rompu (serveur
        // redemarre, stub devenu inutilisable): dans les deux cas la seule
        // voie de sortie correcte est une reconnexion complete.
        if (isSessionExpired(e) || e instanceof java.rmi.RemoteException) {
            SwingUtilities.invokeLater(() -> {
                model.clearSession();
                expiredHandler.onSessionExpired();
            });
        } else {
            model.fireStatus("L'actualisation a échoué\u00A0: " + safeMessage(e), false);
        }
    }

    /** Detecte une session invalide ou expiree retournee par le serveur. */
    private static boolean isSessionExpired(Exception e) {
        String msg = e.getMessage();
        if (msg == null && e.getCause() != null) {
            msg = e.getCause().getMessage();
        }
        return e instanceof ParkingServiceException
                && msg != null
                && (msg.contains("Session invalide") || msg.contains("expiree"));
    }

    private void notifyAction(boolean success, String message) {
        ActionNotifier n = notifier;
        SwingUtilities.invokeLater(() -> n.onAction(success, message));
    }

    /** Traduit toute exception en message lisible: jamais de nom de classe ni de pile. */
    private static String safeMessage(Exception e) {
        return UserMessage.describe(e);
    }
}
