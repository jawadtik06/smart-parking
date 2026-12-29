package com.parking.client;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.client.view.ConnectionDialog;
import com.parking.client.view.LoginDialog;
import com.parking.client.view.MainFrame;
import com.parking.client.view.ui.Theme;

/**
 * Point d'entree de l'interface Desktop Swing (MVC + RMI).
 * Usage: java com.parking.client.ClientMain [hote] [port-rmi]
 *
 * LoginDialog et ConnectionDialog sont des JFrame (non des JDialog modaux):
 * cela garantit la capture du clavier sous XWayland/WSLg ou tout autre
 * gestionnaire de fenetres n'accordant pas le focus aux dialogues modaux.
 * Le blocage jusqu'a la decision de l'utilisateur est assure par le pompage
 * d'evenements partage (ModalEventPump) utilise par chaque fenetre.
 */
public final class ClientMain {

    private ClientMain() {
    }

    public static void main(String[] args) {
        final String host = args.length > 0 ? args[0] : "localhost";
        final int port   = args.length > 1 ? Integer.parseInt(args[1]) : 1099;

        ClientModel model = new ClientModel();

        // La resolution RMI est bloquante: elle reste sur ce thread principal.
        start(host, port, model);
    }

    /**
     * Sequencement du demarrage:
     * - la resolution RMI (registry.lookup) est bloquante: elle s'execute
     *   sur le thread principal, jamais sur l'EDT;
     * - les fenetres (connexion, login) sont construites et pompees sur l'EDT
     *   via invokeAndWait; la boucle de retry RMI continue hors EDT entre
     *   deux affichages;
     * - la fenetre principale est construite sur l'EDT, et le thread principal
     *   attend la fin de session: apres expiration (token invalide ou serveur
     *   redemarre), le cycle connexion + login + fenetre est relance depuis
     *   le debut, ce qui re-resout le stub RMI.
     */
    private static void runOnEdt(Runnable r) {
        try {
            javax.swing.SwingUtilities.invokeAndWait(r);
        } catch (Exception e) {
            Thread.currentThread().interrupt();
            System.exit(1);
        }
    }

    private static void start(String initialHost, int initialPort, ClientModel model) {
        // 0. Theme Swing (sur l'EDT).
        runOnEdt(Theme::install);

        String host = initialHost;
        int port = initialPort;

        // Cycle connexion -> login -> session, relance tant que l'utilisateur
        // demande une reconnexion apres expiration de session.
        while (true) {
            // 1. Connexion au registry RMI (hors EDT, avec boucle de retry).
            ClientController controller = null;
            while (controller == null) {
                ClientController candidate = new ClientController(model, host, port);
                try {
                    candidate.connect();
                    controller = candidate;
                } catch (Exception e) {
                    // Trace technique complete en console, message humain dans le dialogue.
                    System.err.println("RMI injoignable sur " + host + ":" + port + " -> " + e);
                    final String reason = UserMessage.describe(e);
                    final String fh = host;
                    final int fp = port;
                    final String fr = reason;
                    final ConnectionDialog[] dlg = new ConnectionDialog[1];
                    runOnEdt(() -> {
                        dlg[0] = new ConnectionDialog(fh, fp, fr);
                        dlg[0].showAndWait();
                    });
                    if (!dlg[0].isConfirmed()) {
                        System.exit(0);
                    }
                    host = dlg[0].getHost();
                    port = dlg[0].getPort();
                }
            }

            // 2. Authentification (l'appel RMI login s'execute deja dans un SwingWorker).
            final ClientController connected = controller;
            final LoginDialog[] login = new LoginDialog[1];
            runOnEdt(() -> {
                login[0] = new LoginDialog(connected);
                login[0].showAndWait();
            });
            if (!login[0].isAuthenticated()) {
                System.exit(0);
            }

            // 3. Session principale: le verrou est libere quand la fenetre se
            //    ferme apres expiration de session (reconnexion demandee).
            final java.util.concurrent.CountDownLatch sessionOver =
                    new java.util.concurrent.CountDownLatch(1);
            javax.swing.SwingUtilities.invokeLater(() -> {
                MainFrame frame = new MainFrame(connected, model);
                frame.setRestartHook(sessionOver::countDown);
                frame.setVisible(true);
                connected.refreshAll();
            });
            try {
                sessionOver.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            model.clearSession();
        }
    }
}
