package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.ParkingStatusDto;
import com.parking.common.dto.ReservationDto;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.List;

/** Vue des reservations: creation (place automatique ou precise), arrivee, depart, annulation. */
public final class ReservationsPanel extends JPanel implements ClientModel.Listener {

    private final transient ClientController controller;
    private final transient ClientModel model;

    private final JComboBox<String> parkingBox = new JComboBox<>();
    private final JTextField placeField = new JTextField(6);
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Reservation", "Parking", "Place", "Utilisateur", "Creee le", "Statut"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);

    public ReservationsPanel(ClientController controller, ClientModel model) {
        this.controller = controller;
        this.model = model;
        model.addListener(this);
        setLayout(new BorderLayout(8, 8));

        JPanel form = new JPanel();
        form.add(new JLabel("Parking:"));
        form.add(parkingBox);
        form.add(new JLabel("Place precise (ex: P005, optionnel):"));
        form.add(placeField);
        JButton reserveAuto = new JButton("Reserver (place automatique)");
        JButton reservePlace = new JButton("Reserver cette place");
        form.add(reserveAuto);
        form.add(reservePlace);
        form.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        add(form, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(table);
        add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel();
        JButton arrivalButton = new JButton("Confirmer l'arrivee");
        JButton releaseButton = new JButton("Liberer la place (depart)");
        JButton cancelButton = new JButton("Annuler la reservation");
        actions.add(arrivalButton);
        actions.add(releaseButton);
        actions.add(cancelButton);
        add(actions, BorderLayout.SOUTH);

        reserveAuto.addActionListener(e -> {
            String parkingId = (String) parkingBox.getSelectedItem();
            if (parkingId == null) {
                JOptionPane.showMessageDialog(this, "Aucun parking disponible.");
                return;
            }
            for (ParkingStatusDto p : model.getParkings()) {
                if (p.getParkingId().equals(parkingId)) {
                    controller.reserve(p);
                }
            }
        });
        reservePlace.addActionListener(e -> {
            String parkingId = (String) parkingBox.getSelectedItem();
            String place = placeField.getText().trim().toUpperCase();
            if (parkingId == null || place.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Choisissez un parking et une place.");
                return;
            }
            controller.reserveSpecificPlace(parkingId, place);
        });
        arrivalButton.addActionListener(e -> withSelected(ReservationDto.STATUS_ACTIVE, controller::confirmArrival));
        releaseButton.addActionListener(e -> withSelected(ReservationDto.STATUS_IN_USE, controller::releasePlace));
        cancelButton.addActionListener(e -> withSelected(ReservationDto.STATUS_ACTIVE, controller::cancelReservation));
    }

    private interface ReservationAction {
        void run(ReservationDto r);
    }

    private void withSelected(String expectedStatus, ReservationAction action) {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Selectionnez une reservation dans le tableau.");
            return;
        }
        ReservationDto selected = model.getReservations().get(model.getReservations().size() - 1 - row);
        if (!expectedStatus.equals(selected.getStatus())) {
            JOptionPane.showMessageDialog(this,
                    "Action impossible: statut actuel " + selected.getStatus()
                            + " (attendu " + expectedStatus + ").");
            return;
        }
        action.run(selected);
    }

    @Override
    public void modelUpdated() {
        List<String> ids = new ArrayList<>();
        for (ParkingStatusDto p : model.getParkings()) {
            ids.add(p.getParkingId());
        }
        parkingBox.removeAllItems();
        for (String id : ids) {
            parkingBox.addItem(id);
        }

        tableModel.setRowCount(0);
        // affichage du plus ancien au plus recent: le modele est du plus recent au plus ancien
        for (int i = model.getReservations().size() - 1; i >= 0; i--) {
            ReservationDto r = model.getReservations().get(i);
            tableModel.addRow(new Object[]{
                    r.getReservationId(), r.getParkingId(), r.getPlaceId(),
                    r.getUsername(), r.getCreatedAt(), r.getStatus()});
        }
    }
}
