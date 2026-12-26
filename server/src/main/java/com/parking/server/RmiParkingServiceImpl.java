package com.parking.server;

import com.parking.common.ParkingServiceException;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.HistoryEntryDto;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;
import com.parking.common.dto.UserInfo;
import com.parking.common.remote.ParkingService;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;

/** Implementation du service distant RMI expose a l'interface Desktop et au client de test. */
public final class RmiParkingServiceImpl extends UnicastRemoteObject implements ParkingService {

    private static final long serialVersionUID = 1L;

    private final ParkingRegistry registry;
    private final UserStore users;

    public RmiParkingServiceImpl(ParkingRegistry registry, UserStore users) throws RemoteException {
        this.registry = registry;
        this.users = users;
    }

    @Override
    public UserInfo login(String username, String password)
            throws RemoteException, ParkingServiceException {
        return users.login(username, password);
    }

    @Override
    public List<ParkingStatusDto> getParkings(String token) throws RemoteException, ParkingServiceException {
        users.requireValidToken(token);
        return registry.parkingDtos();
    }

    @Override
    public ParkingStatusDto getParking(String token, String parkingId)
            throws RemoteException, ParkingServiceException {
        users.requireValidToken(token);
        return registry.parkingDto(parkingId);
    }

    @Override
    public List<ParkingStatusDto> searchParkings(String token, String query, String city, boolean onlyAvailable)
            throws RemoteException, ParkingServiceException {
        users.requireValidToken(token);
        return registry.search(query, city, onlyAvailable);
    }

    @Override
    public List<HistoryEntryDto> getHistory(String token, int limit)
            throws RemoteException, ParkingServiceException {
        users.requireValidToken(token);
        return registry.recentHistory(limit);
    }

    @Override
    public ReservationDto reservePlace(String token, String parkingId)
            throws RemoteException, ParkingServiceException {
        String username = users.requireValidToken(token);
        return registry.reserve(username, parkingId, null);
    }

    @Override
    public ReservationDto reserveSpecificPlace(String token, String parkingId, String placeId)
            throws RemoteException, ParkingServiceException {
        String username = users.requireValidToken(token);
        return registry.reserve(username, parkingId, placeId);
    }

    @Override
    public void cancelReservation(String token, String reservationId)
            throws RemoteException, ParkingServiceException {
        String username = users.requireValidToken(token);
        registry.cancelReservation(username, isAdmin(username), reservationId);
    }

    @Override
    public void confirmArrival(String token, String reservationId)
            throws RemoteException, ParkingServiceException {
        String username = users.requireValidToken(token);
        registry.confirmArrival(username, isAdmin(username), reservationId);
    }

    @Override
    public void releasePlace(String token, String reservationId)
            throws RemoteException, ParkingServiceException {
        String username = users.requireValidToken(token);
        registry.releasePlace(username, isAdmin(username), reservationId);
    }

    @Override
    public List<ReservationDto> getReservations(String token) throws RemoteException, ParkingServiceException {
        String username = users.requireValidToken(token);
        return registry.reservationDtos(username, isAdmin(username));
    }

    /** Le role accompagne le nom d'utilisateur: les operations sur une reservation
     *  exigent le proprietaire ou un administrateur (voir ParkingRegistry). */
    private boolean isAdmin(String username) {
        return UserInfo.ROLE_ADMIN.equals(users.roleOf(username));
    }

    @Override
    public List<AlertDto> getActiveAlerts(String token) throws RemoteException, ParkingServiceException {
        users.requireValidToken(token);
        return registry.activeAlerts();
    }

    @Override
    public List<ParkingStatusDto> getStatistics(String token) throws RemoteException, ParkingServiceException {
        users.requireValidToken(token);
        return registry.parkingDtos();
    }

    @Override
    public String exportHistoryCsv(String token) throws RemoteException, ParkingServiceException {
        users.requireAdmin(token);
        return registry.historyCsv();
    }

    @Override
    public String exportStatisticsCsv(String token) throws RemoteException, ParkingServiceException {
        users.requireAdmin(token);
        return registry.statisticsCsv();
    }
}
