package com.parking.client;

import com.parking.common.ParkingServiceException;
import org.junit.jupiter.api.Test;

import java.rmi.ConnectException;
import java.rmi.ConnectIOException;
import java.rmi.NoSuchObjectException;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.StubNotFoundException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests de la traduction des exceptions techniques en messages lisibles. */
class UserMessageTest {

    @Test
    void erreursDeConnexionTraduites() {
        assertEquals("Adresse du serveur inconnue\u00A0: vérifiez le nom d'hôte saisi.",
                UserMessage.describe(new UnknownHostException("hote")));
        assertEquals("Le serveur n'a pas répondu dans le délai imparti. Réessayez.",
                UserMessage.describe(new SocketTimeoutException("timeout")));
        assertEquals("Serveur central injoignable\u00A0: vérifiez qu'il est démarré "
                        + "et que l'adresse et le port RMI sont corrects.",
                UserMessage.describe(new ConnectException("refused")));
        assertEquals("Serveur central injoignable\u00A0: vérifiez qu'il est démarré "
                        + "et que l'adresse et le port RMI sont corrects.",
                UserMessage.describe(new ConnectIOException("io")));
        assertEquals("Serveur central injoignable\u00A0: vérifiez qu'il est démarré "
                        + "et que l'adresse et le port RMI sont corrects.",
                UserMessage.describe(new NoSuchObjectException("gone")));
        assertEquals("Serveur central injoignable\u00A0: vérifiez qu'il est démarré "
                        + "et que l'adresse et le port RMI sont corrects.",
                UserMessage.describe(new NotBoundException("name")));
        assertEquals("Serveur central injoignable\u00A0: vérifiez qu'il est démarré "
                        + "et que l'adresse et le port RMI sont corrects.",
                UserMessage.describe(new StubNotFoundException("stub")));
        assertEquals("Serveur central injoignable\u00A0: vérifiez qu'il est démarré "
                        + "et que l'adresse et le port RMI sont corrects.",
                UserMessage.describe(new java.net.ConnectException("refused")));
        assertEquals("Communication interrompue avec le serveur (réseau coupé ou serveur redémarré).",
                UserMessage.describe(new SocketException("reset")));
        assertEquals("Communication interrompue avec le serveur (réseau coupé ou serveur redémarré).",
                UserMessage.describe(new RemoteException("transport")));
    }

    @Test
    void erreursMetierTransmisesTellesQuelles() {
        assertEquals("Place P003 deja reservee ou occupee",
                UserMessage.describe(new ParkingServiceException("Place P003 deja reservee ou occupee")));
        assertEquals("Opération refusée par le serveur.",
                UserMessage.describe(new ParkingServiceException(null)));
        assertEquals("Opération refusée par le serveur.",
                UserMessage.describe(new ParkingServiceException("  ")));
        assertEquals("Une erreur inattendue est survenue. Le détail technique est consigné dans la console.",
                UserMessage.describe(new IllegalStateException("interne")));
    }

    @Test
    void classificationConnectiviteVersusRefusFonctionnel() {
        assertTrue(UserMessage.isConnectivity(new ConnectException("x")));
        assertTrue(UserMessage.isConnectivity(new RemoteException("y")));
        assertTrue(UserMessage.isConnectivity(new SocketTimeoutException("z")));
        assertTrue(UserMessage.isConnectivity(
                new RuntimeException(new UnknownHostException("nested"))));
        assertFalse(UserMessage.isConnectivity(
                new ParkingServiceException("Place P003 deja reservee ou occupee")));
        assertFalse(UserMessage.isConnectivity(new IllegalArgumentException("local")));
    }

    @Test
    void causesImbriqueesEtCyclesPotentialises() {
        RemoteException wrapped = new RemoteException("outer",
                new SocketException("inner"));
        assertTrue(UserMessage.isConnectivity(wrapped));
        RuntimeException a = new RuntimeException("a");
        RuntimeException b = new RuntimeException("b", a);
        // Pas de cycle: simple chaine profonde, decrite sans boucle infinie.
        assertEquals("Une erreur inattendue est survenue. Le détail technique est consigné dans la console.",
                UserMessage.describe(b));
    }
}
