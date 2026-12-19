package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.ParkingStatusDto;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;

/** Vue principale: tableau de bord des parkings, filtres, resume global et alertes. */
public final class DashboardPanel extends JPanel implements ClientModel.Listener {

    private final ClientController controller;
    private final ClientModel model;

    private final JTextField queryField = new JTextField(12);
    private final JTextField cityField = new JTextField(10);
    private final JCheckBox onlyAvailable = new JCheckBox("Disponible uniquement");
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Parking", "Nom", "Ville", "Total", "Occupees", "Reservees", "Disponibles",
                    "Taux", "Agent", "Dernier message"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final JLabel summaryLabel = new JLabel(" ");
    private final JPanel alertBanner = new JPanel(new GridLayout(0, 1));
    private final JLabel detailLabel = new JLabel("Selectionnez un parking pour voir le detail.");

    public DashboardPanel(ClientController controller, ClientModel model) {
        this.controller = controller;
        this.model = model;
        model.addListener(this);
        setLayout(new BorderLayout(8, 8));

        JPanel filters = new JPanel();
        filters.add(new JLabel("Recherche:"));
        filters.add(queryField);
        filters.add(new JLabel("Ville:"));
        filters.add(cityField);
        filters.add(onlyAvailable);
        JButton searchButton = new JButton("Filtrer");
        JButton resetButton = new JButton("Reinitialiser");
        JButton refreshButton = new JButton("Actualiser");
        JButton reserveButton = new JButton("Reserver une place");
        filters.add(searchButton);
        filters.add(resetButton);
        filters.add(refreshButton);
        filters.add(reserveButton);
        filters.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        add(filters, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(22);
        table.getColumnModel().getColumn(7).setCellRenderer(new RateRenderer());
        table.getColumnModel().getColumn(8).setCellRenderer(new StatusRenderer());
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(900, 260));
        add(scroll, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout());
        summaryLabel.setBorder(BorderFactory.createTitledBorder("Resume global"));
        south.add(summaryLabel, BorderLayout.NORTH);
        detailLabel.setBorder(BorderFactory.createTitledBorder("Detail du parking selectionne"));
        south.add(detailLabel, BorderLayout.CENTER);
        alertBanner.setBorder(BorderFactory.createTitledBorder("Alertes actives"));
        alertBanner.setPreferredSize(new Dimension(900, 90));
        south.add(alertBanner, BorderLayout.SOUTH);
        add(south, BorderLayout.SOUTH);

        searchButton.addActionListener(e ->
                controller.search(queryField.getText(), cityField.getText(), onlyAvailable.isSelected()));
        resetButton.addActionListener(e -> {
            queryField.setText("");
            cityField.setText("");
            onlyAvailable.setSelected(false);
            controller.refreshAll();
        });
        refreshButton.addActionListener(e -> controller.refreshAll());
        reserveButton.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) {
                javax.swing.JOptionPane.showMessageDialog(this, "Selectionnez d'abord un parking.");
                return;
            }
            String parkingId = (String) tableModel.getValueAt(row, 0);
            for (ParkingStatusDto dto : model.getParkings()) {
                if (dto.getParkingId().equals(parkingId)) {
                    controller.reserve(dto);
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> updateDetail());
    }

    @Override
    public void modelUpdated() {
        tableModel.setRowCount(0);
        int totalAll = 0;
        int occupiedAll = 0;
        int reservedAll = 0;
        for (ParkingStatusDto p : model.getParkings()) {
            tableModel.addRow(new Object[]{
                    p.getParkingId(), p.getName(), p.getCity(),
                    p.getTotalPlaces(), p.getOccupiedPlaces(), p.getReservedPlaces(),
                    p.getAvailablePlaces(),
                    String.format("%.0f%%", p.getOccupancyRate() * 100),
                    p.getAgentStatus(), p.getLastSeen()});
            totalAll += p.getTotalPlaces();
            occupiedAll += p.getOccupiedPlaces();
            reservedAll += p.getReservedPlaces();
        }
        summaryLabel.setText(String.format("Parkings connectes: %d | Places totales: %d | Occupees: %d | "
                        + "Reservees: %d | Disponibles: %d",
                model.getParkings().size(), totalAll, occupiedAll, reservedAll,
                totalAll - occupiedAll - reservedAll));

        alertBanner.removeAll();
        List<AlertDto> alerts = model.getAlerts();
        if (alerts.isEmpty()) {
            alertBanner.add(new JLabel("Aucune alerte active."));
        } else {
            for (AlertDto a : alerts) {
                JLabel label = new JLabel("[" + a.getAlertType() + "] " + a.getParkingId() + " - " + a.getMessage());
                label.setForeground(new Color(0xB00020));
                alertBanner.add(label);
            }
        }
        updateDetail();
        revalidate();
        repaint();
    }

    private void updateDetail() {
        int row = table.getSelectedRow();
        if (row < 0) {
            detailLabel.setText("Selectionnez un parking pour voir le detail.");
            return;
        }
        String parkingId = (String) tableModel.getValueAt(row, 0);
        for (ParkingStatusDto p : model.getParkings()) {
            if (p.getParkingId().equals(parkingId)) {
                detailLabel.setText(String.format(
                        "%s (%s, %s) - total %d, occupees %d, reservees %d, disponibles %d, taux %.0f%%, agent %s",
                        p.getParkingId(), p.getName(), p.getCity(), p.getTotalPlaces(),
                        p.getOccupiedPlaces(), p.getReservedPlaces(), p.getAvailablePlaces(),
                        p.getOccupancyRate() * 100, p.getAgentStatus()));
            }
        }
    }

    private static final class RateRenderer extends DefaultTableCellRenderer {
        @Override
        protected void setValue(Object value) {
            setText(String.valueOf(value));
            String s = String.valueOf(value).replace("%", "");
            try {
                double rate = Double.parseDouble(s);
                if (rate >= 80) {
                    setForeground(new Color(0xB00020));
                } else if (rate >= 50) {
                    setForeground(new Color(0xB26A00));
                } else {
                    setForeground(new Color(0x1B5E20));
                }
            } catch (NumberFormatException e) {
                setForeground(Color.BLACK);
            }
        }
    }

    private static final class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        protected void setValue(Object value) {
            setText(String.valueOf(value));
            setForeground("ONLINE".equals(value) ? new Color(0x1B5E20) : new Color(0xB00020));
        }
    }
}
