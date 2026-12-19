package com.parking.client.controller;

import com.parking.client.ServiceLocator;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;
import com.parking.common.remote.ParkingService;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * Controleur MVC: encapsule tous les appels RMI (executes hors du thread EDT
 * via SwingWorker) et met a jour le modele.
 */
public final class ClientController {

    private final ClientModel model;
    private final String host;
    private final int port;
    private ParkingService service;

    public ClientController(ClientModel model, String host, int port) {
        this.model = model;
        this.host = host;
        this.port = port;
    }

    public ClientModel getModel() {
        return model;
    }

    /** Connexion initiale au registry RMI (doit etre appele avant login). */
    public void connect() throws Exception {
        this.service = ServiceLocator.lookup(host, port);
    }

    public boolean login(String username, char[] password) {
        try {
            UserInfo info = service.login(username, new String(password));
            model.setUserInfo(info);
            refreshAll();
            return true;
        } catch (Exception e) {
            model.fireStatus("Echec de connexion: " + e.getMessage());
            return false;
        }
    }

    public void refreshAll() {
        if (model.getUserInfo() == null) {
            return;
        }
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                try {
                    String token = model.getUserInfo().getToken();
                    model.setParkings(service.getParkings(token));
                    model.setReservations(service.getReservations(token));
                    model.setHistory(service.getHistory(token, 200));
                    model.setAlerts(service.getActiveAlerts(token));
                    model.fireStatus("Derniere mise a jour: " + java.time.LocalTime.now());
                } catch (Exception e) {
                    model.fireStatus("Erreur de rafraichissement: " + e.getMessage());
                }
                return null;
            }

            @Override
            protected void done() {
                model.fire();
            }
        }.execute();
    }

    public void reserve(ParkingStatusDto parking) {
        async("Reservation confirmee: place ", () -> {
            ReservationDto r = service.reservePlace(model.getUserInfo().getToken(), parking.getParkingId());
            return "Place " + r.getPlaceId() + " reservee dans " + parking.getParkingId()
                    + " (reservation " + r.getReservationId() + ")";
        });
    }

    public void reserveSpecificPlace(String parkingId, String placeId) {
        async("Place reservee", () -> {
            ReservationDto r = service.reserveSpecificPlace(
                    model.getUserInfo().getToken(), parkingId, placeId);
            return "Place " + r.getPlaceId() + " reservee (" + r.getReservationId() + ")";
        });
    }

    public void cancelReservation(ReservationDto r) {
        async("Reservation annulee", () -> {
            service.cancelReservation(model.getUserInfo().getToken(), r.getReservationId());
            return "Reservation " + r.getReservationId() + " annulee";
        });
    }

    public void confirmArrival(ReservationDto r) {
        async("Arrivee confirmee", () -> {
            service.confirmArrival(model.getUserInfo().getToken(), r.getReservationId());
            return "Arrivee confirmee pour la place " + r.getPlaceId();
        });
    }

    public void releasePlace(ReservationDto r) {
        async("Place liberee", () -> {
            service.releasePlace(model.getUserInfo().getToken(), r.getReservationId());
            return "Place " + r.getPlaceId() + " liberee";
        });
    }

    public void search(String query, String city, boolean onlyAvailable) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                try {
                    List<ParkingStatusDto> found = service.searchParkings(
                            model.getUserInfo().getToken(), query, city, onlyAvailable);
                    model.setParkings(found);
                    model.fireStatus(found.size() + " parking(s) correspond(ent) au filtre");
                } catch (Exception e) {
                    model.fireStatus("Erreur de recherche: " + e.getMessage());
                }
                return null;
            }

            @Override
            protected void done() {
                model.fire();
            }
        }.execute();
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
                    model.fireStatus("Export CSV realise: " + file.getAbsolutePath());
                } catch (Exception e) {
                    model.fireStatus("Echec de l'export: " + e.getMessage());
                }
                return null;
            }

            @Override
            protected void done() {
                model.fire();
            }
        }.execute();
    }

    private interface RemoteCall {
        String call() throws Exception;
    }

    private void async(String okPrefix, RemoteCall call) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                try {
                    String message = call.call();
                    model.fireStatus(message);
                } catch (Exception e) {
                    model.fireStatus("Echec: " + e.getMessage());
                }
                return null;
            }

            @Override
            protected void done() {
                refreshAll();
            }
        }.execute();
    }

    public static void runOnEdt(Runnable r) {
        SwingUtilities.invokeLater(r);
    }
}
