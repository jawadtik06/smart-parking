package com.parking.common.remote;

import com.parking.common.ParkingServiceException;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Service distant RMI expose par le serveur central et consomme par
 * l'interface Desktop Swing et par le client de test.
 */
public interface ParkingService extends Remote {

    /** Authentifie un utilisateur et retourne un jeton de session + role. */
    UserInfo login(String username, String password) throws RemoteException, ParkingServiceException;

    /** Liste l'etat consolide de tous les parkings connus. */
    List<ParkingStatusDto> getParkings(String token) throws RemoteException, ParkingServiceException;

    /** Etat detaille d'un parking. */
    ParkingStatusDto getParking(String token, String parkingId) throws RemoteException, ParkingServiceException;

    /**
     * Recherche/filtrage des parkings: identifiant ou nom (query), ville,
     * disponibilite exigee (onlyAvailable).
     */
    List<ParkingStatusDto> searchParkings(String token, String query, String city, boolean onlyAvailable)
            throws RemoteException, ParkingServiceException;

    /** Historique des operations et evenements (plus recent en premier). */
    List<HistoryEntryDto> getHistory(String token, int limit) throws RemoteException, ParkingServiceException;

    /** Reserver automatiquement la premiere place libre d'un parking. */
    ReservationDto reservePlace(String token, String parkingId) throws RemoteException, ParkingServiceException;

    /** Reserver une place precise (echec si deja reservee ou occupee). */
    ReservationDto reserveSpecificPlace(String token, String parkingId, String placeId)
            throws RemoteException, ParkingServiceException;

    /** Annuler une reservation active. */
    void cancelReservation(String token, String reservationId) throws RemoteException, ParkingServiceException;

    /** Confirmer l'arrivee du vehicule: la place reservee devient occupee. */
    void confirmArrival(String token, String reservationId) throws RemoteException, ParkingServiceException;

    /** Liberer la place a la sortie du vehicule. */
    void releasePlace(String token, String reservationId) throws RemoteException, ParkingServiceException;

    /** Reservations: toutes si administrateur, les siennes sinon. */
    List<ReservationDto> getReservations(String token) throws RemoteException, ParkingServiceException;

    /** Alertes courantes (seuil, parking complet, agents indisponibles, anomalies). */
    List<AlertDto> getActiveAlerts(String token) throws RemoteException, ParkingServiceException;

    /** Taux d'occupation par parking (statistiques). */
    List<ParkingStatusDto> getStatistics(String token) throws RemoteException, ParkingServiceException;

    /** Export CSV de l'historique (role administrateur requis). */
    String exportHistoryCsv(String token) throws RemoteException, ParkingServiceException;

    /** Export CSV des statistiques d'occupation (role administrateur requis). */
    String exportStatisticsCsv(String token) throws RemoteException, ParkingServiceException;
}
