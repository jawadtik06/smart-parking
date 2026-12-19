package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.HistoryEntryDto;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;

/** Vue de l'historique des operations et evenements, avec export CSV (admin). */
public final class HistoryPanel extends JPanel implements ClientModel.Listener {

    private final transient ClientController controller;
    private final transient ClientModel model;
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Horodatage", "Type", "Parking", "Acteur", "Details"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);

    public HistoryPanel(ClientController controller, ClientModel model) {
        this.controller = controller;
        this.model = model;
        model.addListener(this);
        setLayout(new BorderLayout(8, 8));

        JPanel top = new JPanel();
        JButton refresh = new JButton("Actualiser");
        JButton exportHistory = new JButton("Exporter l'historique (CSV)");
        JButton exportStats = new JButton("Exporter les statistiques (CSV)");
        exportHistory.setEnabled(model.isAdmin());
        exportStats.setEnabled(model.isAdmin());
        top.add(refresh);
        top.add(exportHistory);
        top.add(exportStats);
        top.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        add(top, BorderLayout.NORTH);

        add(new JScrollPane(table), BorderLayout.CENTER);

        refresh.addActionListener(e -> controller.refreshAll());
        exportHistory.addActionListener(e -> chooseFile(false));
        exportStats.addActionListener(e -> chooseFile(true));
    }

    private void chooseFile(boolean statistics) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File(statistics ? "statistiques.csv" : "historique.csv"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            controller.exportCsv(chooser.getSelectedFile(), statistics);
        }
    }

    @Override
    public void modelUpdated() {
        tableModel.setRowCount(0);
        for (HistoryEntryDto h : model.getHistory()) {
            tableModel.addRow(new Object[]{
                    h.getTimestamp(), h.getType(), h.getParkingId(), h.getActor(), h.getDetails()});
        }
    }
}
