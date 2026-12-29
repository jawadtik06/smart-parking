package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.client.view.ui.Bay;
import com.parking.client.view.ui.Paragraph;
import com.parking.client.view.ui.RowsTable;
import com.parking.client.view.ui.RowsTable.Column;
import com.parking.client.view.ui.Sheet;
import com.parking.client.view.ui.SignComboBoxUI;
import com.parking.client.view.ui.SignTextFieldUI;
import com.parking.client.view.ui.Stack;
import com.parking.client.view.ui.Theme;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;

import javax.swing.DefaultComboBoxModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Vue des reservations: creation (premiere place libre ou place precise), puis
 * suivi de la reservation selectionnee. Le volet de droite ne propose que les
 * actions permises par son statut.
 */
public final class ReservationsPanel extends JPanel implements ClientModel.Listener {

    private final transient ClientController controller;
    private final transient ClientModel model;

    private final JLabel headline = Theme.headline(" ");
    private final JLabel summary = Theme.soft(" ");
    private final JComboBox<ParkingStatusDto> parkingBox = new JComboBox<>(new DefaultComboBoxModel<>());
    private final JTextField placeField = new JTextField(12);
    private final JButton reserveButton = Theme.button("Réserver", Theme.Kind.PRIMARY);
    private final JLabel parkingHint = Theme.soft(" ");
    private final JPanel body = new JPanel(new BorderLayout(Theme.PAGE, 0));
    private final RowsTable<ReservationDto> table;
    private final Detail detail = new Detail();
    private boolean updatingParkings;

    public ReservationsPanel(ClientController controller, ClientModel model) {
        super(new BorderLayout(0, 20));
        this.controller = controller;
        this.model = model;
        setBorder(Theme.pad(24, Theme.PAGE, 24, Theme.PAGE));

        table = new RowsTable<>(ReservationDto::getReservationId,
                new Column<ReservationDto>("Place", 80, ReservationDto::getPlaceId).strong(),
                new Column<ReservationDto>("Parking", 200, r -> model.parkingName(r.getParkingId())),
                new Column<ReservationDto>("Statut", 130, r -> Labels.reservationStatus(r.getStatus()))
                        .icon(r -> statusIcon(r.getStatus())),
                new Column<ReservationDto>("Créée", 110, r -> Labels.time(r.getCreatedAt()))
                        .orderBy(r -> String.valueOf(r.getCreatedAt())),
                new Column<ReservationDto>("Utilisateur", 110, ReservationDto::getUsername),
                new Column<ReservationDto>("Référence", 90, ReservationDto::getReservationId)
                        .orderBy(ReservationsPanel::sequence).soft());
        table.getAccessibleContext().setAccessibleName("Réservations");

        Stack top = new Stack();
        top.append(headline, 0);
        top.append(summary, 2);
        top.append(buildForm(), 18);
        add(top, BorderLayout.NORTH);

        body.add(Theme.scroll(table), BorderLayout.CENTER);
        body.add(detail, BorderLayout.EAST);
        body.setVisible(false);
        add(body, BorderLayout.CENTER);

        table.onSelection(() -> detail.show(table.selected()));
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                ReservationDto r = table.selected();
                if (e.getClickCount() == 2 && r != null
                        && ReservationDto.STATUS_ACTIVE.equals(r.getStatus())) {
                    controller.confirmArrival(r);
                }
            }
        });
        model.addListener(this);
    }

    private JPanel buildForm() {
        parkingBox.setRenderer(SignComboBoxUI.renderer(ReservationsPanel::describe));
        parkingBox.setPreferredSize(new Dimension(380, Theme.CONTROL_HEIGHT));
        parkingBox.addActionListener(e -> {
            if (!updatingParkings) {
                updateForm();
            }
        });
        placeField.putClientProperty(SignTextFieldUI.PLACEHOLDER, "Première libre");
        placeField.setToolTipText("Laissez vide pour la première place libre, ou saisissez P005 ou 5.");
        placeField.addActionListener(e -> reserve());
        placeField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateForm();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateForm();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateForm();
            }
        });
        reserveButton.addActionListener(e -> reserve());

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 0, 5, 12);
        form.add(Theme.fieldLabel("Parking", parkingBox), c);
        form.add(Theme.fieldLabel("Place", placeField), c);
        c.gridy = 1;
        c.insets = new Insets(0, 0, 0, 12);
        form.add(parkingBox, c);
        form.add(placeField, c);
        form.add(reserveButton, c);
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(parkingHint, c);
        return form;
    }

    // ------------------------------------------------------------------
    // Reservation
    // ------------------------------------------------------------------

    /** Prepare le formulaire pour ce parking (depuis le tableau de bord). */
    void choosePlaceIn(String parkingId) {
        for (int i = 0; i < parkingBox.getItemCount(); i++) {
            if (parkingBox.getItemAt(i).getParkingId().equals(parkingId)) {
                parkingBox.setSelectedIndex(i);
            }
        }
        placeField.selectAll();
        placeField.requestFocusInWindow();
    }

    private void reserve() {
        ParkingStatusDto parking = selectedParking();
        if (parking == null) {
            return;
        }
        String place = normalizePlace(placeField.getText());
        if (place != null) {
            controller.reserveSpecificPlace(parking.getParkingId(), place);
        } else if (parking.getAvailablePlaces() <= 0) {
            // Donnees potentiellement anciennes: le serveur reste l'autorite finale.
            Sheet.ask(this, new Sheet.Request(parking.getName() + " est complet",
                    "Il l'était à la dernière mise à jour. La réservation aboutira seulement "
                            + "si une place vient de se libérer.",
                    "Essayer quand même", () -> controller.reserve(parking.getParkingId())));
        } else {
            controller.reserve(parking.getParkingId());
        }
        placeField.setText("");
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

    private void askCancel(ReservationDto r) {
        Sheet.ask(this, new Sheet.Request("Annuler la réservation de la place " + r.getPlaceId() + " ?",
                "La place redevient libre immédiatement et pourra être réservée par quelqu'un d'autre.",
                "Annuler la réservation", Theme.Kind.DANGER, "Garder la place",
                () -> controller.cancelReservation(r), () -> { }));
    }

    // ------------------------------------------------------------------
    // Rafraichissement (selection preservee)
    // ------------------------------------------------------------------

    @Override
    public void modelUpdated() {
        rebuildCombo();
        updateForm();

        List<ReservationDto> rows = new ArrayList<>(model.getReservations());
        // La derniere reservation creee reste ainsi visible en premiere ligne.
        rows.sort(Comparator.comparing((ReservationDto r) -> String.valueOf(r.getCreatedAt())).reversed());
        body.setVisible(!rows.isEmpty());
        table.setRows(rows);
        detail.show(table.selected());

        long open = rows.stream().filter(r -> ReservationDto.STATUS_ACTIVE.equals(r.getStatus())
                || ReservationDto.STATUS_IN_USE.equals(r.getStatus())).count();
        headline.setText(open == 0 ? "Aucune réservation en cours"
                : Labels.count((int) open, "réservation en cours", "réservations en cours"));
        summary.setText(rows.isEmpty() ? "Choisissez un parking pour réserver votre première place."
                : rows.size() + " au total, terminées et annulées comprises.");
    }

    private ParkingStatusDto selectedParking() {
        return (ParkingStatusDto) parkingBox.getSelectedItem();
    }

    /** Actualise la liste des parkings, sauf pendant que l'utilisateur la consulte. */
    private void rebuildCombo() {
        if (parkingBox.isPopupVisible()) {
            return;
        }
        ParkingStatusDto previous = selectedParking();
        DefaultComboBoxModel<ParkingStatusDto> next = new DefaultComboBoxModel<>();
        for (ParkingStatusDto p : model.getParkings()) {
            next.addElement(p);
            if (previous != null && previous.getParkingId().equals(p.getParkingId())) {
                next.setSelectedItem(p);
            }
        }
        updatingParkings = true;
        parkingBox.setModel(next);
        updatingParkings = false;
    }

    private void updateForm() {
        ParkingStatusDto p = selectedParking();
        String place = normalizePlace(placeField.getText());
        reserveButton.setText(place == null ? "Réserver" : "Réserver " + place);
        reserveButton.setEnabled(p != null);
        parkingBox.setEnabled(p != null);
        placeField.setEnabled(p != null);
        parkingHint.setText(p == null ? "Aucun parking à proposer pour le moment."
                : ParkingBoard.online(p) ? " " : "Agent hors ligne: le serveur refusera la réservation.");
    }

    private static String describe(ParkingStatusDto p) {
        String free = !ParkingBoard.online(p) ? "hors ligne"
                : p.getAvailablePlaces() <= 0 ? "complet"
                : Labels.count(p.getAvailablePlaces(), "libre", "libres");
        return p.getName() + " (" + free + ")";
    }

    private static Icon statusIcon(String status) {
        return (switch (String.valueOf(status)) {
            case ReservationDto.STATUS_ACTIVE -> Bay.RESERVED;
            case ReservationDto.STATUS_IN_USE -> Bay.OCCUPIED;
            case ReservationDto.STATUS_CANCELLED -> Bay.CANCELLED;
            default -> Bay.FREE;
        }).icon();
    }

    /** R2 avant R10: tri sur le numero, pas sur le texte. */
    private static Long sequence(ReservationDto r) {
        String digits = String.valueOf(r.getReservationId()).replaceAll("\\D", "");
        try {
            return digits.isEmpty() ? 0L : Long.parseLong(digits);
        } catch (NumberFormatException e) {
            return Long.MAX_VALUE;
        }
    }

    /** Volet de droite: ou en est la reservation, et ce que l'on peut en faire. */
    private final class Detail extends JPanel {

        private final JLabel title = Theme.title(" ");
        private final JLabel parking = Theme.soft(" ");
        private final Stack steps = new Stack();
        private final JButton arrival = Theme.button("Confirmer l'arrivée", Theme.Kind.PRIMARY);
        private final JButton release = Theme.button("Libérer la place", Theme.Kind.PRIMARY);
        private final JButton cancel = Theme.button("Annuler la réservation", Theme.Kind.DANGER);
        private final Paragraph help = new Paragraph("", Theme.DETAIL_WIDTH);
        private transient ReservationDto shown;

        Detail() {
            super(new BorderLayout());
            setPreferredSize(new Dimension(Theme.DETAIL_WIDTH, 0));
            Stack content = new Stack();
            content.append(title, 4);
            content.append(parking, 2);
            content.append(steps, 18);
            content.append(help, 10);
            content.append(arrival, 22);
            content.append(release, 22);
            content.append(cancel, 10);
            add(content, BorderLayout.NORTH);
            arrival.addActionListener(e -> controller.confirmArrival(shown));
            release.addActionListener(e -> controller.releasePlace(shown));
            cancel.addActionListener(e -> askCancel(shown));
        }

        void show(ReservationDto r) {
            shown = r;
            String status = r == null ? "" : r.getStatus();
            boolean active = ReservationDto.STATUS_ACTIVE.equals(status);
            boolean inUse = ReservationDto.STATUS_IN_USE.equals(status);
            arrival.setVisible(active);
            cancel.setVisible(active);
            release.setVisible(inUse);
            parking.setVisible(r != null);
            steps.removeAll();
            if (r == null) {
                title.setText("Aucune sélection");
                help.setText("Sélectionnez une réservation pour confirmer une arrivée, "
                        + "libérer la place ou annuler.");
            } else {
                title.setText("Place " + r.getPlaceId());
                parking.setText(model.parkingName(r.getParkingId()));
                help.setText(active ? "Confirmez l'arrivée lorsque le véhicule est garé."
                        : inUse ? "Libérez la place au départ du véhicule."
                        : ReservationDto.STATUS_CANCELLED.equals(status)
                                ? "Cette réservation a été annulée, la place est de nouveau libre."
                                : "Le véhicule est parti, la place est de nouveau libre.");
                if (ReservationDto.STATUS_CANCELLED.equals(status)) {
                    step(ReservationDto.STATUS_ACTIVE, false);
                    step(ReservationDto.STATUS_CANCELLED, true);
                } else {
                    step(ReservationDto.STATUS_ACTIVE, active);
                    step(ReservationDto.STATUS_IN_USE, inUse);
                    step(ReservationDto.STATUS_COMPLETED, !active && !inUse);
                }
            }
            revalidate();
            repaint();
        }

        /** Une etape du cycle de vie; l'etape en cours est mise en evidence. */
        private void step(String status, boolean current) {
            JLabel l = Theme.label(Labels.reservationStatus(status),
                    current ? Theme.bold(15) : Theme.text(14), current ? Theme.INK : Theme.INK_SOFT);
            l.setIcon(statusIcon(status));
            l.setIconTextGap(12);
            l.setBorder(Theme.pad(7, 10, 6, 10));
            l.setOpaque(current);
            l.setBackground(Theme.SIGN_TINT);
            steps.append(l, 0);
        }
    }
}
