package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.client.view.ui.Bay;
import com.parking.client.view.ui.Paragraph;
import com.parking.client.view.ui.Sheet;
import com.parking.client.view.ui.SignComboBoxUI;
import com.parking.client.view.ui.SignTextFieldUI;
import com.parking.client.view.ui.Stack;
import com.parking.client.view.ui.Theme;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.ParkingStatusDto;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * Tableau de bord: le panneau de jalonnement, ses filtres, le detail du parking
 * selectionne et les alertes en cours. La selection survit aux rafraichissements
 * periodiques: elle est identifiee par l'identifiant du parking.
 */
public final class DashboardPanel extends JPanel implements ClientModel.Listener {

    /** Attente apres la derniere frappe avant d'interroger le serveur. */
    private static final int TYPING_DELAY_MS = 250;

    private enum Order {
        ID("Identifiant", Comparator.comparing(ParkingStatusDto::getParkingId)),
        NAME("Nom", Comparator.comparing(ParkingStatusDto::getName, String.CASE_INSENSITIVE_ORDER)),
        FREE("Places libres", Comparator.comparingInt(ParkingStatusDto::getAvailablePlaces).reversed()),
        RATE("Taux d'occupation", Comparator.comparingDouble(ParkingStatusDto::getOccupancyRate).reversed());

        private final String label;
        private final transient Comparator<ParkingStatusDto> comparator;

        Order(String label, Comparator<ParkingStatusDto> comparator) {
            this.label = label;
            this.comparator = comparator;
        }
    }

    private final transient ClientController controller;
    private final transient ClientModel model;
    private final transient Consumer<String> choosePlace;

    private final JLabel headline = Theme.headline(" ");
    private final JLabel summary = Theme.soft(" ");
    private final JTextField queryField = new JTextField(17);
    private final JTextField cityField = new JTextField(11);
    private final JCheckBox onlyAvailable = new JCheckBox("Avec places libres");
    private final JButton clearButton = Theme.button("Effacer", Theme.Kind.QUIET);
    private final JComboBox<Order> orderBox = new JComboBox<>(Order.values());
    private final Timer typing = new Timer(TYPING_DELAY_MS, e -> applyFilter());

    private final ParkingBoard board = new ParkingBoard();
    private final JLabel alertsTitle = Theme.subtitle(" ");
    private final AlertList alertList;
    private final JScrollPane alertScroll;
    private final Detail detail = new Detail();

    /** @param choosePlace ouvre le formulaire de reservation pour le parking donne */
    public DashboardPanel(ClientController controller, ClientModel model, Consumer<String> choosePlace) {
        super(new BorderLayout(0, 20));
        this.controller = controller;
        this.model = model;
        this.choosePlace = choosePlace;
        this.alertList = new AlertList(model);
        this.alertScroll = Theme.scroll(alertList);
        setBorder(Theme.pad(24, Theme.PAGE, 24, Theme.PAGE));

        Stack top = new Stack();
        top.append(headline, 0);
        top.append(summary, 2);
        top.append(buildFilters(), 18);
        add(top, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(Theme.PAGE, 0));
        body.add(new BoardOverAlerts(), BorderLayout.CENTER);
        body.add(detail, BorderLayout.EAST);
        add(body, BorderLayout.CENTER);

        board.onSelection(this::updateDetail);
        board.onOpen(this::reserveSelected);
        model.addListener(this);
    }

    private JPanel buildFilters() {
        queryField.putClientProperty(SignTextFieldUI.PLACEHOLDER, "Rechercher un parking");
        queryField.getAccessibleContext().setAccessibleName("Rechercher un parking");
        cityField.putClientProperty(SignTextFieldUI.PLACEHOLDER, "Ville");
        cityField.getAccessibleContext().setAccessibleName("Ville");
        orderBox.setRenderer(SignComboBoxUI.renderer(o -> o.label));
        clearButton.setVisible(false);
        typing.setRepeats(false);

        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.add(fixed(queryField));
        row.add(Box.createHorizontalStrut(10));
        row.add(fixed(cityField));
        row.add(Box.createHorizontalStrut(16));
        row.add(onlyAvailable);
        row.add(Box.createHorizontalStrut(10));
        row.add(clearButton);
        row.add(Box.createHorizontalGlue());
        JLabel orderLabel = Theme.soft("Trier par");
        orderLabel.setLabelFor(orderBox);
        row.add(orderLabel);
        row.add(Box.createHorizontalStrut(10));
        row.add(fixed(orderBox));

        DocumentListener onType = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                typing.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                typing.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                typing.restart();
            }
        };
        queryField.getDocument().addDocumentListener(onType);
        cityField.getDocument().addDocumentListener(onType);
        queryField.addActionListener(e -> applyFilter());
        cityField.addActionListener(e -> applyFilter());
        onlyAvailable.addActionListener(e -> applyFilter());
        orderBox.addActionListener(e -> showParkings());
        clearButton.addActionListener(e -> {
            queryField.setText("");
            cityField.setText("");
            onlyAvailable.setSelected(false);
            applyFilter();
            queryField.requestFocusInWindow();
        });
        return row;
    }

    private static <C extends Component> C fixed(C c) {
        c.setMaximumSize(c.getPreferredSize());
        return c;
    }

    // ------------------------------------------------------------------
    // Actions
    // ------------------------------------------------------------------

    private boolean filtering() {
        return !queryField.getText().isBlank() || !cityField.getText().isBlank() || onlyAvailable.isSelected();
    }

    private void applyFilter() {
        typing.stop();
        clearButton.setVisible(filtering());
        if (filtering()) {
            controller.search(queryField.getText(), cityField.getText(), onlyAvailable.isSelected());
        } else {
            controller.clearSearch();
        }
    }

    /**
     * Reserve la premiere place libre du parking selectionne, apres confirmation.
     * Un parking complet ou hors ligne n'est pas bloque ici: les donnees affichees
     * peuvent dater de quelques secondes et le serveur reste l'autorite finale.
     */
    private void reserveSelected() {
        ParkingStatusDto p = board.selected();
        if (p == null) {
            return;
        }
        String title = "Réserver une place ?";
        String body;
        String confirm = "Réserver";
        if (!ParkingBoard.online(p)) {
            title = p.getName() + " est hors ligne";
            body = "Son dernier message date de " + Labels.time(p.getLastSeen())
                    + ". Le serveur refusera la réservation si l'agent n'est pas revenu.";
            confirm = "Essayer quand même";
        } else if (p.getAvailablePlaces() <= 0) {
            title = p.getName() + " est complet";
            body = "Il l'était à la dernière mise à jour. La réservation aboutira seulement "
                    + "si une place vient de se libérer.";
            confirm = "Essayer quand même";
        } else {
            body = p.getName() + ", " + Labels.count(p.getAvailablePlaces(), "place libre", "places libres")
                    + ". La première vous sera attribuée.";
        }
        Sheet.ask(this, new Sheet.Request(title, body, confirm,
                () -> controller.reserve(p.getParkingId())));
    }

    // ------------------------------------------------------------------
    // Rafraichissement
    // ------------------------------------------------------------------

    @Override
    public void modelUpdated() {
        showParkings();
        updateSummary();
        List<AlertDto> alerts = model.getAlerts();
        alertList.setAlerts(alerts);
        alertScroll.setVisible(!alerts.isEmpty());
        alertsTitle.setText(alerts.isEmpty() ? "Aucune alerte active"
                : Labels.count(alerts.size(), "alerte active", "alertes actives"));
        revalidate();
    }

    private void showParkings() {
        List<ParkingStatusDto> parkings = new ArrayList<>(model.getParkings());
        parkings.sort(((Order) orderBox.getSelectedItem()).comparator);
        if (filtering()) {
            board.setEmptyMessage("Aucun parking trouvé", "Modifiez la recherche ou effacez les filtres.");
        } else {
            board.setEmptyMessage("Aucun parking connecté",
                    "Un parking s'affiche ici dès que son agent rejoint le serveur.");
        }
        board.setParkings(parkings);
    }

    private void updateSummary() {
        List<ParkingStatusDto> parkings = model.getParkings();
        int total = 0;
        int occupied = 0;
        int available = 0;
        int offline = 0;
        for (ParkingStatusDto p : parkings) {
            total += p.getTotalPlaces();
            occupied += p.getOccupiedPlaces();
            available += p.getAvailablePlaces();
            offline += ParkingBoard.online(p) ? 0 : 1;
        }
        if (parkings.isEmpty()) {
            headline.setText("Aucune place à afficher");
            summary.setText(filtering() ? "Aucun parking ne correspond aux filtres." : "Aucun parking suivi.");
            return;
        }
        headline.setText(Labels.count(available, "place libre", "places libres") + " sur " + total);
        summary.setText(Labels.count(parkings.size(), "parking", "parkings")
                + (filtering() ? " selon vos filtres" : "")
                + (offline == 0 ? "" : ", dont " + offline + " hors ligne")
                + ", " + (total == 0 ? "" : Labels.percent((double) occupied / total) + " d'occupation"));
    }

    private void updateDetail() {
        detail.show(board.selected());
    }

    /** Volet de droite: les chiffres exacts du parking selectionne et la reservation. */
    private final class Detail extends JPanel {

        private final JLabel name = Theme.title(" ");
        private final JLabel place = Theme.soft(" ");
        private final Stack notices = new Stack();
        private final JLabel free = value();
        private final JLabel reserved = value();
        private final JLabel occupied = value();
        private final JLabel total = value();
        private final JLabel rate = value();
        private final JLabel lastSeen = value();
        private final Stack content = new Stack();

        Detail() {
            super(new BorderLayout());
            setPreferredSize(new Dimension(Theme.DETAIL_WIDTH, 0));
            content.append(name, 4);
            content.append(place, 2);
            content.append(notices, 0);
            // Les actions precedent les chiffres: elles restent visibles dans une petite fenetre.
            JButton reserve = Theme.button("Réserver une place", Theme.Kind.PRIMARY);
            JButton choose = Theme.button("Choisir une place précise", Theme.Kind.SECONDARY);
            reserve.addActionListener(e -> reserveSelected());
            choose.addActionListener(e -> choosePlace.accept(board.selected().getParkingId()));
            content.append(reserve, 18);
            content.append(choose, 10);
            content.append(fact("Libres", Bay.FREE.icon(), free), 16);
            content.append(fact("Réservées", Bay.RESERVED.icon(), reserved), 0);
            content.append(fact("Occupées", Bay.OCCUPIED.icon(), occupied), 0);
            content.append(fact("Total", null, total), 0);
            content.append(fact("Taux d'occupation", null, rate), 0);
            content.append(fact("Dernier message", null, lastSeen), 0);
            JScrollPane scroll = Theme.scroll(content);
            scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            add(scroll, BorderLayout.CENTER);
            content.setVisible(false);
        }

        private static JLabel value() {
            return Theme.label(" ", Theme.semibold(15), Theme.INK);
        }

        private static JPanel fact(String label, Icon icon, JLabel value) {
            JPanel row = new JPanel(new BorderLayout());
            JLabel l = Theme.soft(label);
            l.setIcon(icon);
            l.setIconTextGap(10);
            row.add(l, BorderLayout.WEST);
            row.add(value, BorderLayout.EAST);
            row.setBorder(BorderFactory.createCompoundBorder(Theme.ruleBelow(), Theme.pad(9, 0, 8, 0)));
            return row;
        }

        void show(ParkingStatusDto p) {
            content.setVisible(p != null);
            if (p == null) {
                return;
            }
            name.setText(p.getName());
            name.setToolTipText(p.getName());
            place.setText(p.getCity() + " (" + p.getParkingId() + ")");
            free.setText(String.valueOf(p.getAvailablePlaces()));
            reserved.setText(String.valueOf(p.getReservedPlaces()));
            occupied.setText(String.valueOf(p.getOccupiedPlaces()));
            total.setText(String.valueOf(p.getTotalPlaces()));
            rate.setText(Labels.percent(p.getOccupancyRate()));
            lastSeen.setText(Labels.time(p.getLastSeen()));

            notices.removeAll();
            for (AlertDto a : model.getAlerts()) {
                if (p.getParkingId().equals(a.getParkingId())) {
                    notices.append(notice(a), 10);
                }
            }
            revalidate();
        }

        private static JPanel notice(AlertDto a) {
            JPanel row = new JPanel(new BorderLayout(10, 0));
            JLabel sign = new JLabel(AlertList.icon(a, 20));
            sign.setVerticalAlignment(JLabel.TOP);
            Color ink = "OCCUPANCY_THRESHOLD".equals(a.getAlertType()) ? Theme.INK : Theme.FULL;
            row.add(sign, BorderLayout.WEST);
            row.add(new Paragraph(Labels.alert(a.getAlertType()), Theme.DETAIL_WIDTH - 40,
                    Theme.semibold(14), ink), BorderLayout.CENTER);
            row.getAccessibleContext().setAccessibleDescription(a.getMessage());
            return row;
        }
    }

    /** Le panneau prend la hauteur de ses lignes; les alertes occupent ce qui reste. */
    private final class BoardOverAlerts extends JPanel {

        private static final int GAP = 22;
        private static final int TITLE = 24;

        BoardOverAlerts() {
            super(null);
            add(board);
            add(alertsTitle);
            add(alertScroll);
        }

        @Override
        public void doLayout() {
            int w = getWidth();
            int h = getHeight();
            int wanted = board.getPreferredSize().height;
            // Deux alertes visibles si possible; une seule quand le panneau manque de place.
            int shown = Math.min(2, model.getAlerts().size());
            if (shown == 2 && wanted > h - below(2)) {
                shown = 1;
            }
            int boardHeight = Math.min(wanted, Math.max(board.getMinimumSize().height, h - below(shown)));
            board.setBounds(0, 0, w, boardHeight);
            int y = boardHeight + GAP;
            alertsTitle.setBounds(0, y, w, TITLE);
            y += TITLE + 6;
            alertScroll.setBounds(0, y, w, Math.max(0, h - y));
        }

        private static int below(int alerts) {
            return GAP + TITLE + (alerts == 0 ? 0 : 6 + alerts * AlertList.ROW_HEIGHT);
        }
    }
}
