package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Vue des reservations: creation (place automatique ou precise), confirmation
 * d'arrivee, liberation de place et annulation.
 */
public final class ReservationsPanel extends JPanel implements ClientModel.Listener {

    private final transient ClientController controller;
    private final transient ClientModel model;

    private final JComboBox<ParkingStatusDto> parkingBox = new JComboBox<>(new DefaultComboBoxModel<>());
    private final JTextField placeField = new JTextField(10);
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Reservation", "Parking", "Place", "Utilisateur", "Creee le", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    /** Lignes affichees, du plus recent au plus ancien; index de ligne (modele) -> reservation. */
    private final List<ReservationDto> rows = new ArrayList<>();
    /** Identifiants affiches dans le combo, pour detecter les changements reels. */
    private String comboSignature = "";

    private JButton arrivalButton;
    private JButton releaseButton;
    private JButton cancelButton;
    private JLabel parkingHint;

    public ReservationsPanel(ClientController controller, ClientModel model) {
        this.controller = controller;
        this.model = model;
        model.addListener(this);
        setBackground(Theme.BG);
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        add(buildForm(), BorderLayout.NORTH);
        add(buildTableCard(), BorderLayout.CENTER);
        add(buildActions(), BorderLayout.SOUTH);

        wireActions();
    }

    // ------------------------------------------------------------------
    // Construction de l'interface
    // ------------------------------------------------------------------

    private JPanel buildForm() {
        JPanel card = Theme.card(8, 10, 8, 10);
        card.setLayout(new BorderLayout(10, 4));

        JLabel title = Theme.strongLabel("Nouvelle reservation", Theme.PRIMARY);
        card.add(title, BorderLayout.NORTH);

        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        fields.setOpaque(false);
        parkingBox.setRenderer(new ParkingComboRenderer());
        parkingBox.setPreferredSize(new Dimension(360, 28));
        fields.add(Theme.strongLabel("Parking:", Theme.TEXT));
        fields.add(parkingBox);
        fields.add(Theme.strongLabel("Place precise:", Theme.TEXT));
        placeField.setToolTipText("Formats acceptes: P005, p5, 5, place 5 (vide = place automatique)");
        fields.add(placeField);
        JButton reserveAuto = Theme.button("Reserver une place automatiquement", true);
        JButton reservePlace = Theme.button("Reserver cette place", false);
        fields.add(reserveAuto);
        fields.add(reservePlace);

        parkingHint = new JLabel(" ");
        parkingHint.setForeground(Theme.MUTED);
        parkingHint.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        card.add(fields, BorderLayout.CENTER);
        card.add(parkingHint, BorderLayout.SOUTH);

        reserveAuto.addActionListener(e -> reserveAutomatic());
        reservePlace.addActionListener(e -> reserveSpecific());
        placeField.addActionListener(e -> reserveSpecific());
        return card;
    }

    private JPanel buildTableCard() {
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setCellRenderer(new Theme.StripeRenderer());
        table.getColumnModel().getColumn(2).setCellRenderer(new Theme.StripeRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(new StatusRenderer());
        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));

        JPanel card = Theme.card(6, 6, 6, 6);
        card.setLayout(new BorderLayout(0, 6));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActions() {
        JPanel card = Theme.card(6, 10, 6, 10);
        card.setLayout(new BorderLayout(10, 6));

        JLabel title = Theme.strongLabel("Actions sur la reservation selectionnee", Theme.PRIMARY);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        arrivalButton = Theme.button("Confirmer l'arrivee", false);
        releaseButton = Theme.button("Liberer la place (depart)", false);
        cancelButton = Theme.button("Annuler la reservation", false);
        buttons.add(arrivalButton);
        buttons.add(releaseButton);
        buttons.add(cancelButton);

        JLabel legend = new JLabel("Cycle de vie: ACTIVE (reserver) \u2192 IN_USE (confirmer l'arrivee) "
                + "\u2192 COMPLETED (liberer) — CANCELLED apres annulation.");
        legend.setForeground(Theme.MUTED);

        card.add(title, BorderLayout.NORTH);
        card.add(buttons, BorderLayout.CENTER);
        card.add(legend, BorderLayout.SOUTH);
        return card;
    }

    private void wireActions() {
        arrivalButton.addActionListener(e -> withSelected(ReservationDto.STATUS_ACTIVE, controller::confirmArrival));
        releaseButton.addActionListener(e -> withSelected(ReservationDto.STATUS_IN_USE, controller::releasePlace));
        cancelButton.addActionListener(e -> withSelected(ReservationDto.STATUS_ACTIVE, controller::cancelReservation));
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionButtons();
            }
        });
        parkingBox.addActionListener(e -> updateParkingHint());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    ReservationDto selected = selectedReservation();
                    if (selected != null && ReservationDto.STATUS_ACTIVE.equals(selected.getStatus())) {
                        controller.confirmArrival(selected);
                    }
                }
            }
        });
    }

    // ------------------------------------------------------------------
    // Actions utilisateur
    // ------------------------------------------------------------------

    private void reserveAutomatic() {
        ParkingStatusDto parking = selectedParking();
        if (parking == null) {
            JOptionPane.showMessageDialog(this,
                    "Aucun parking n'est disponible. Verifiez que les agents sont connectes.",
                    "Reservation impossible", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (parking.getAvailablePlaces() <= 0) {
            // Cliche potentiellement obsolete: le serveur reste l'autorite finale.
            int retryFull = JOptionPane.showConfirmDialog(this,
                    "Aucune place disponible dans " + parking.getParkingId()
                            + " selon les dernieres donnees recues.\n"
                            + "Tenter la reservation quand meme ?",
                    "Parking complet", JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (retryFull != JOptionPane.YES_OPTION) {
                return;
            }
        }
        controller.reserve(parking.getParkingId());
    }

    private void reserveSpecific() {
        ParkingStatusDto parking = selectedParking();
        if (parking == null) {
            JOptionPane.showMessageDialog(this,
                    "Choisissez d'abord un parking dans la liste deroulante.",
                    "Reservation impossible", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String place = normalizePlace(placeField.getText());
        if (place == null) {
            JOptionPane.showMessageDialog(this,
                    "Saisissez un identifiant de place valide, par exemple P005.",
                    "Place invalide", JOptionPane.WARNING_MESSAGE);
            return;
        }
        controller.reserveSpecificPlace(parking.getParkingId(), place);
    }

    /**
     * Normalise la saisie vers l'identifiant canonique "P005".
     * Accepte: "P005", "p5", "5", "place 5", "P-5", etc.
     */
    static String normalizePlace(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim().toUpperCase().replace("PLACE", "")
                .replaceAll("[^A-Z0-9]", "");
        if (s.isEmpty()) {
            return null;
        }
        try {
            if (s.matches("\\d+")) {
                return String.format("P%03d", Integer.parseInt(s));
            }
            if (s.matches("P\\d+")) {
                return String.format("P%03d", Integer.parseInt(s.substring(1)));
            }
        } catch (NumberFormatException ignored) {
            // nombre trop grand: on laisse le serveur refuser proprement
        }
        return s;
    }

    private interface ReservationAction {
        void run(ReservationDto r);
    }

    private void withSelected(String expectedStatus, ReservationAction action) {
        ReservationDto selected = selectedReservation();
        if (selected == null) {
            JOptionPane.showMessageDialog(this,
                    "Selectionnez une reservation dans le tableau.",
                    "Aucune selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!expectedStatus.equals(selected.getStatus())) {
            JOptionPane.showMessageDialog(this,
                    String.format("Action impossible pour la reservation %s: statut actuel %s (statut attendu %s).",
                            selected.getReservationId(), selected.getStatus(), expectedStatus),
                    "Action non applicable", JOptionPane.WARNING_MESSAGE);
            return;
        }
        action.run(selected);
    }

    // ------------------------------------------------------------------
    // Rafraichissement (selection preservee)
    // ------------------------------------------------------------------

    @Override
    public void modelUpdated() {
        rebuildCombo();
        rebuildTable();
        updateParkingHint();
        updateActionButtons();
        revalidate();
        repaint();
    }

    private ParkingStatusDto selectedParking() {
        return parkingBox.getItemAt(parkingBox.getSelectedIndex());
    }

    /** Met a jour le combo uniquement si la liste des parkings a change; conserve la selection. */
    @SuppressWarnings("unchecked")
    private void rebuildCombo() {
        List<ParkingStatusDto> parkings = model.getParkings();
        StringBuilder signature = new StringBuilder();
        for (ParkingStatusDto p : parkings) {
            signature.append(p.getParkingId()).append('|');
        }
        String previous = selectedParking() == null ? null : selectedParking().getParkingId();
        if (signature.length() == comboSignature.length()
                && signature.toString().equals(comboSignature)) {
            // Aucun changement: on ne touche pas au modele pour ne pas fermer
            // la liste deroulante pendant que l'utilisateur l'utilise.
            return;
        }
        comboSignature = signature.toString();
        DefaultComboBoxModel<ParkingStatusDto> comboModel =
                (DefaultComboBoxModel<ParkingStatusDto>) parkingBox.getModel();
        comboModel.removeAllElements();
        for (ParkingStatusDto p : parkings) {
            comboModel.addElement(p);
        }
        if (previous != null) {
            for (int i = 0; i < comboModel.getSize(); i++) {
                if (previous.equals(comboModel.getElementAt(i).getParkingId())) {
                    comboModel.setSelectedItem(comboModel.getElementAt(i));
                    return;
                }
            }
        }
        if (comboModel.getSize() > 0) {
            comboModel.setSelectedItem(comboModel.getElementAt(0));
        }
    }

    /** Reconstruit le tableau en conservant la selection (par identifiant de reservation). */
    private void rebuildTable() {
        String previousSelection = selectedReservationId();
        tableModel.setRowCount(0);
        rows.clear();
        List<ReservationDto> reservations = model.getReservations();
        // Affichage du plus recent au plus ancien: la derniere reservation
        // creee reste ainsi visible en premiere ligne.
        for (int i = reservations.size() - 1; i >= 0; i--) {
            ReservationDto r = reservations.get(i);
            rows.add(r);
            tableModel.addRow(new Object[]{
                    r.getReservationId(), r.getParkingId(), r.getPlaceId(),
                    r.getUsername(), r.getCreatedAt(), r.getStatus()});
        }
        if (previousSelection != null) {
            for (int i = 0; i < rows.size(); i++) {
                if (previousSelection.equals(rows.get(i).getReservationId())) {
                    int viewRow = table.convertRowIndexToView(i);
                    if (viewRow >= 0) {
                        table.setRowSelectionInterval(viewRow, viewRow);
                    }
                    break;
                }
            }
        }
    }

    private String selectedReservationId() {
        ReservationDto selected = selectedReservation();
        return selected == null ? null : selected.getReservationId();
    }

    private ReservationDto selectedReservation() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        return modelRow >= 0 && modelRow < rows.size() ? rows.get(modelRow) : null;
    }

    private void updateParkingHint() {
        ParkingStatusDto p = selectedParking();
        if (p == null) {
            parkingHint.setText("Aucun parking connecte pour le moment.");
            return;
        }
        parkingHint.setText(String.format("%s — %d place(s) disponible(s) sur %d (agent %s).",
                p.getName(), p.getAvailablePlaces(), p.getTotalPlaces(), p.getAgentStatus()));
    }

    private void updateActionButtons() {
        ReservationDto selected = selectedReservation();
        String status = selected == null ? null : selected.getStatus();
        arrivalButton.setEnabled(ReservationDto.STATUS_ACTIVE.equals(status));
        releaseButton.setEnabled(ReservationDto.STATUS_IN_USE.equals(status));
        cancelButton.setEnabled(ReservationDto.STATUS_ACTIVE.equals(status));
    }

    // ------------------------------------------------------------------
    // Renderers
    // ------------------------------------------------------------------

    /** Element du combo: identifiant, nom, ville et disponibilites du parking. */
    private static final class ParkingComboRenderer implements ListCellRenderer<ParkingStatusDto> {
        private final javax.swing.DefaultListCellRenderer delegate = new javax.swing.DefaultListCellRenderer();

        @Override
        public Component getListCellRendererComponent(JList<? extends ParkingStatusDto> list,
                                                      ParkingStatusDto value, int index,
                                                      boolean selected, boolean focus) {
            JLabel label = (JLabel) delegate.getListCellRendererComponent(list, "", index, selected, focus);
            if (value != null) {
                label.setText(String.format("%s — %s (%s) · %d place(s) libre(s)",
                        value.getParkingId(), value.getName(), value.getCity(), value.getAvailablePlaces()));
                if (!"ONLINE".equals(value.getAgentStatus())) {
                    label.setForeground(Theme.DANGER);
                } else if (value.getAvailablePlaces() <= 0) {
                    label.setForeground(Theme.WARNING);
                }
            }
            label.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return label;
        }
    }

    /** Cellule de statut coloree (ACTIVE bleu, IN_USE orange, termine vert, annule rouge). */
    private static final class StatusRenderer extends Theme.StripeRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean sel, boolean focus,
                                                      int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
            String s = String.valueOf(value);
            Color color;
            switch (s) {
                case ReservationDto.STATUS_ACTIVE -> color = Theme.PRIMARY;
                case ReservationDto.STATUS_IN_USE -> color = Theme.WARNING;
                case ReservationDto.STATUS_COMPLETED -> color = Theme.ACCENT;
                case ReservationDto.STATUS_CANCELLED -> color = Theme.DANGER;
                default -> color = Theme.MUTED;
            }
            setForeground(color);
            setFont(getFont().deriveFont(Font.BOLD));
            setHorizontalAlignment(SwingConstants.CENTER);
            return c;
        }
    }
}
