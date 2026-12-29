package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.client.view.ui.NavButton;
import com.parking.client.view.ui.RefreshIcon;
import com.parking.client.view.ui.RoadSign;
import com.parking.client.view.ui.Sheet;
import com.parking.client.view.ui.SignButtonUI;
import com.parking.client.view.ui.Theme;
import com.parking.client.view.ui.Toast;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.time.format.DateTimeFormatter;

/**
 * Fenetre principale: barre de navigation, vues et comptes rendus d'operations.
 * Gere egalement l'expiration de session (token invalide ou serveur
 * redemarre): une reconnexion complete est alors proposee, qui ferme la
 * fenetre et relance le cycle connexion + authentification.
 */
public final class MainFrame extends JFrame implements ClientModel.Listener {

    private static final int REFRESH_MS = 4000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final transient ClientModel model;
    private final CardLayout cards = new CardLayout();
    private final JPanel views = new JPanel(cards);
    private final JPanel nav = new JPanel();
    private final ButtonGroup navGroup = new ButtonGroup();
    private final ReservationsPanel reservations;
    private final NavButton reservationsTab;
    private final NavButton alertsTab;
    private final JLabel freshness = Theme.soft(" ");
    private final JLabel userLabel = Theme.label(" ", Theme.semibold(14), Theme.INK);
    private final JLabel problem = Theme.label(" ", Theme.semibold(14), Theme.FULL);
    private final transient Timer refreshTimer;
    private transient volatile Runnable restartHook;
    private boolean sessionExpiredShown;

    public MainFrame(ClientController controller, ClientModel model) {
        super("Gestion intelligente de parkings");
        this.model = model;
        setIconImages(Theme.windowIcons());
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        nav.setLayout(new BoxLayout(nav, BoxLayout.X_AXIS));
        reservations = new ReservationsPanel(controller, model);
        DashboardPanel dashboard = new DashboardPanel(controller, model, this::openReservationForm);
        addView("Tableau de bord", dashboard).setSelected(true);
        reservationsTab = addView("Réservations", reservations);
        addView("Historique", new HistoryPanel(controller, model));
        alertsTab = addView("Alertes", new AlertsPanel(model));

        JPanel top = new JPanel(new BorderLayout());
        top.add(buildHeader(controller), BorderLayout.NORTH);
        top.add(buildProblemBar(), BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);
        add(views, BorderLayout.CENTER);

        Toast toast = new Toast(getRootPane());
        controller.setActionNotifier(toast::show);
        controller.setSessionExpiredHandler(this::proposeReconnection);

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refresh");
        getRootPane().getActionMap().put("refresh", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                controller.refreshAll();
            }
        });

        model.addListener(this);
        refreshTimer = new Timer(REFRESH_MS, e -> controller.refreshAll());
        refreshTimer.start();

        setMinimumSize(new Dimension(1024, 680));
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1240, screen.width), Math.min(840, screen.height));
        setLocationRelativeTo(null);
    }

    /** Hook appele apres fermeture de la fenetre pour relancer une session. */
    public void setRestartHook(Runnable hook) {
        this.restartHook = hook;
    }

    private NavButton addView(String title, JPanel view) {
        NavButton tab = new NavButton(title);
        tab.addActionListener(e -> cards.show(views, title));
        navGroup.add(tab);
        nav.add(tab);
        views.add(view, title);
        return tab;
    }

    private void openReservationForm(String parkingId) {
        reservationsTab.doClick();
        reservations.choosePlaceIn(parkingId);
    }

    private JPanel buildHeader(ClientController controller) {
        JLabel sign = new JLabel(RoadSign.PARKING.icon(32));
        sign.setBorder(Theme.pad(0, 0, 0, 14));

        JButton refresh = Theme.button("", Theme.Kind.QUIET);
        refresh.setIcon(new RefreshIcon());
        refresh.setToolTipText("Actualiser (F5)");
        refresh.getAccessibleContext().setAccessibleName("Actualiser");
        refresh.setMaximumSize(refresh.getPreferredSize());
        refresh.addActionListener(e -> controller.refreshAll());

        JPanel left = new JPanel(new BorderLayout());
        left.add(sign, BorderLayout.WEST);
        left.add(nav, BorderLayout.CENTER);

        JPanel right = new JPanel();
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        right.add(freshness);
        right.add(Box.createHorizontalStrut(4));
        right.add(refresh);
        right.add(Box.createHorizontalStrut(18));
        right.add(userLabel);

        JPanel header = new JPanel(new BorderLayout());
        header.setPreferredSize(new Dimension(0, 60));
        header.setBorder(BorderFactory.createCompoundBorder(
                Theme.ruleBelow(), Theme.pad(0, Theme.PAGE, 0, Theme.PAGE)));
        header.add(left, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    /** Bandeau visible uniquement lorsque les donnees affichees ne sont plus a jour. */
    private JLabel buildProblemBar() {
        problem.setIcon(RoadSign.WARNING.icon(20));
        problem.setIconTextGap(12);
        problem.setOpaque(true);
        problem.setBackground(Theme.FULL_TINT);
        problem.setBorder(Theme.pad(10, Theme.PAGE, 10, Theme.PAGE));
        problem.setVisible(false);
        return problem;
    }

    /**
     * Session expiree ou serveur perdu: le hook fourni par ClientMain relance
     * le cycle connexion + login, ce qui re-resout le stub RMI et le jeton.
     */
    private void proposeReconnection() {
        if (sessionExpiredShown) {
            return;
        }
        sessionExpiredShown = true;
        refreshTimer.stop();
        Sheet.ask(getRootPane(), new Sheet.Request("Votre session est terminée",
                "Le serveur a redémarré ou n'est plus joignable. Reconnectez-vous pour continuer.",
                "Se reconnecter", Theme.Kind.PRIMARY, "Quitter",
                () -> {
                    dispose();
                    Runnable hook = restartHook;
                    if (hook != null) {
                        hook.run();
                    }
                },
                () -> System.exit(0)));
    }

    @Override
    public void modelUpdated() {
        boolean ok = model.isConnectionOk();
        problem.setVisible(!ok && model.getUserInfo() != null);
        problem.setText(model.getStatusMessage());
        freshness.setText(model.getLastRefresh() == null ? " "
                : "À jour à " + model.getLastRefresh().format(TIME));
        userLabel.setText(model.getUserInfo() == null ? " "
                : model.getUserInfo().getUsername());
        userLabel.setToolTipText(model.getUserInfo() == null ? null
                : Labels.role(model.getUserInfo().getRole()));
        alertsTab.putClientProperty(SignButtonUI.BADGE, model.getAlerts().size());
        nav.revalidate();
        nav.repaint();
    }
}
