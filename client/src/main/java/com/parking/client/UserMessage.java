package com.parking.client;

import com.parking.common.ParkingServiceException;

import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.rmi.ConnectException;
import java.rmi.ConnectIOException;
import java.rmi.NoSuchObjectException;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.StubNotFoundException;

/**
 * Traduction des exceptions techniques en messages lisibles par l'utilisateur.
 *
 * Objectif: aucune chaine brute du type "java.rmi.ConnectException: ..." ne
 * doit atteindre l'interface. Les classes d'exceptions, piles d'appels et
 * details de transport restent confines au journal console (System.err).
 * Les messages produits ne divulguent ni version, ni hote, ni structure
 * interne du serveur.
 */
public final class UserMessage {

    private UserMessage() {
    }

    /** Message court, en francais, adapte a la cause reelle de l'echec. */
    public static String describe(Throwable e) {
        if (hasCause(e, UnknownHostException.class)) {
            return "Adresse du serveur inconnue\u00A0: vérifiez le nom d'hôte saisi.";
        }
        if (hasCause(e, SocketTimeoutException.class)) {
            return "Le serveur n'a pas répondu dans le délai imparti. Réessayez.";
        }
        if (hasCause(e, ConnectException.class, ConnectIOException.class,
                java.net.ConnectException.class, NoSuchObjectException.class,
                NotBoundException.class, StubNotFoundException.class)) {
            return "Serveur central injoignable\u00A0: vérifiez qu'il est démarré "
                    + "et que l'adresse et le port RMI sont corrects.";
        }
        if (hasCause(e, SocketException.class, RemoteException.class)) {
            return "Communication interrompue avec le serveur (réseau coupé ou serveur redémarré).";
        }
        if (e instanceof ParkingServiceException) {
            String m = e.getMessage();
            return m == null || m.isBlank() ? "Opération refusée par le serveur." : m;
        }
        return "Une erreur inattendue est survenue. Le détail technique est consigné dans la console.";
    }

    /** Vrai si l'echec vient du transport/reseau et non d'un refus fonctionnel. */
    public static boolean isConnectivity(Throwable e) {
        return hasCause(e, UnknownHostException.class, SocketTimeoutException.class,
                ConnectException.class, ConnectIOException.class,
                java.net.ConnectException.class, NoSuchObjectException.class,
                NotBoundException.class, StubNotFoundException.class,
                SocketException.class, RemoteException.class);
    }

    /** Parcourt la chaine de causes sans boucler sur les cycles. */
    private static boolean hasCause(Throwable e, Class<?>... types) {
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            for (Class<?> type : types) {
                if (type.isInstance(t)) {
                    return true;
                }
            }
        }
        return false;
    }
}
