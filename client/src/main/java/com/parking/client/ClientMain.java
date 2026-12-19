package com.parking.client;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.client.view.LoginDialog;
import com.parking.client.view.MainFrame;

import javax.swing.SwingUtilities;

/**
 * Point d'entree de l'interface Desktop Swing (MVC + RMI).
 * Usage: java com.parking.client.ClientMain [hote] [port-rmi]
 */
public final class ClientMain {

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 1099;

        ClientModel model = new ClientModel();
        ClientController controller = new ClientController(model, host, port);
        try {
            controller.connect();
        } catch (Exception e) {
            System.err.println("Serveur RMI injoignable sur " + host + ":" + port + " -> " + e.getMessage());
            System.exit(1);
        }

        SwingUtilities.invokeLater(() -> {
            LoginDialog login = new LoginDialog(null, controller);
            login.setVisible(true);
            if (!login.isAuthenticated()) {
                System.exit(0);
            }
            MainFrame frame = new MainFrame(controller, model);
            frame.setVisible(true);
            controller.refreshAll();
        });
    }
}
