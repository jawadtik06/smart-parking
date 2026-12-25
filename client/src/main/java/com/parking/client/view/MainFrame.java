package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

/**
 * Fenetre principale: bandeau d'identite, onglets, barre d'etat.
 * Gere egalement l'expiration de session (token invalide ou serveur
 * redemarre): un dialogue propose alors une reconnexion complete, qui
 * ferme la fenetre et relance le cycle connexion + authentification.
 */
public final class MainFrame extends JFrame implements ClientModel.Listener {

    private final transient ClientModel model;
    private final JLabel userLabel = new JLabel(" ");
    private final JLabel connectionLabel = Theme.statusDotLabel("Synchronisation...", Theme.WARNING);
    private final JLabel statusBar = new JLabel(" ");
    private transient Timer refreshTimer;
    private volatile transient Runnable restartHook;
    private boolean sessionExpiredDialogShown = false;

    public MainFrame(ClientController controller, ClientModel model) {
        super("Gestion intelligente de parkings");
        this.model = model;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Theme.BG);

        add(buildHeader(), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Tableau de bord", new DashboardPanel(controller, model));
        tabs.addTab("Reservations", new ReservationsPanel(controller, model));
        tabs.addTab("Historique", new HistoryPanel(controller, model));
        tabs.addTab("Alertes", new AlertsPanel(controller, model));
        tabs.setBackground(Theme.BG);
        tabs.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        add(tabs, BorderLayout.CENTER);

        add(buildStatusBar(), BorderLayout.SOUTH);

        // Notifications d'echec d'action (reservation, annulation, etc.)
        controller.setActionNotifier((success, message) -> {
            if (!success) {
                JOptionPane.showMessageDialog(this, message,
                        "Echec de l'operation", JOptionPane.ERROR_MESSAGE);
            }
        });

        // Session expiree ou serveur perdu: proposer une reconnexion complete
        // (le hook fourni par ClientMain ferme la fenetre et relance le cycle
        // connexion + login, ce qui re-resout le stub RMI et le jeton).
        controller.setSessionExpiredHandler(() -> {
            if (sessionExpiredDialogShown) {
                return;
            }
            sessionExpiredDialogShown = true;
            int choice = JOptionPane.showConfirmDialog(this,
                    "Votre session a expire (token invalide ou serveur redemarre).\n"
                            + "Se reconnecter maintenant ?",
                    "Session expiree", JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) {
                System.exit(0);
            }
            if (refreshTimer != null) {
                refreshTimer.stop();
            }
            dispose();
            Runnable hook = restartHook;
            if (hook != null) {
                hook.run();
            }
        });

        model.addListener(this);
        refreshTimer = new Timer(4000, e -> controller.refreshAll());
        refreshTimer.setInitialDelay(4000);
        refreshTimer.start();

        setMinimumSize(new Dimension(1024, 680));
        setSize(1200, 780);
        setLocationRelativeTo(null);
    }

    /** Hook appele apres fermeture de la fenetre pour relancer une session. */
    public void setRestartHook(Runnable hook) {
        this.restartHook = hook;
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.PRIMARY);
        header.setPreferredSize(new Dimension(0, 50));
        header.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));

        JLabel title = new JLabel("Gestion intelligente de parkings");
        title.setForeground(Color.WHITE);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 17));

        userLabel.setForeground(Color.WHITE);
        userLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        userLabel.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);

        header.add(title, BorderLayout.WEST);
        header.add(userLabel, BorderLayout.EAST);
        return header;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBackground(new Color(0xEAEFF4));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.LINE),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        statusBar.setForeground(Theme.TEXT);
        connectionLabel.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        bar.add(statusBar, BorderLayout.CENTER);
        bar.add(connectionLabel, BorderLayout.EAST);
        return bar;
    }

    @Override
    public void modelUpdated() {
        statusBar.setText(model.getStatusMessage());
        boolean ok = model.isConnectionOk();
        connectionLabel.setText("\u25CF  " + (ok ? "Connecte" : "Probleme de communication"));
        connectionLabel.setForeground(ok ? Theme.ACCENT : Theme.DANGER);
        String identity = model.getUserInfo() == null ? " "
                : model.getUserInfo().getUsername() + " — " + model.getUserInfo().getRole();
        userLabel.setText(identity);
    }
}
