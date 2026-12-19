package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.Timer;
import java.awt.BorderLayout;

/** Fenetre principale de l'interface Desktop (onglets: bord, reservations, historique, alertes). */
public final class MainFrame extends JFrame implements ClientModel.Listener {

    private final transient ClientModel model;
    private final JLabel statusBar = new JLabel(" ");

    public MainFrame(ClientController controller, ClientModel model) {
        super("Gestion intelligente de parkings - Supervision");
        this.model = model;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Tableau de bord", new DashboardPanel(controller, model));
        tabs.addTab("Reservations", new ReservationsPanel(controller, model));
        tabs.addTab("Historique", new HistoryPanel(controller, model));
        tabs.addTab("Alertes", new AlertsPanel(controller, model));
        add(tabs, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);

        model.addListener(this);
        // Actualisation automatique toutes les 2 secondes
        new Timer(2000, e -> controller.refreshAll()).start();

        setSize(1000, 620);
        setLocationRelativeTo(null);
    }

    @Override
    public void modelUpdated() {
        statusBar.setText(model.getStatusMessage());
    }
}
