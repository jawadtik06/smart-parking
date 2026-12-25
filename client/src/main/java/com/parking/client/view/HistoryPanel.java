package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.HistoryEntryDto;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;

/** Historique des operations et evenements, avec compteur et export CSV (admin). */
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
    private final JLabel countLabel = new JLabel("0 evenement");
    private JButton exportHistory;
    private JButton exportStats;

    public HistoryPanel(ClientController controller, ClientModel model) {
        this.controller = controller;
        this.model = model;
        model.addListener(this);
        setBackground(Theme.BG);
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        JPanel top = Theme.card(8, 10, 8, 10);
        top.setLayout(new BorderLayout(10, 4));
        top.add(Theme.strongLabel("Journal des operations", Theme.PRIMARY), BorderLayout.NORTH);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        JButton refresh = Theme.button("Actualiser", false);
        exportHistory = Theme.button("Exporter l'historique (CSV)", true);
        exportStats = Theme.button("Exporter les statistiques (CSV)", true);
        buttons.add(refresh);
        buttons.add(exportHistory);
        buttons.add(exportStats);
        countLabel.setForeground(Theme.MUTED);
        top.add(buttons, BorderLayout.CENTER);
        top.add(countLabel, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        Theme.styleTable(table);
        table.getColumnModel().getColumn(1).setCellRenderer(new TypeRenderer());
        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        JPanel card = Theme.card(6, 6, 6, 6);
        card.setLayout(new BorderLayout());
        card.add(scroll, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(0, 0));
        add(card, BorderLayout.CENTER);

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
        int rows = 0;
        for (HistoryEntryDto h : model.getHistory()) {
            tableModel.addRow(new Object[]{
                    h.getTimestamp(), h.getType(), h.getParkingId(), h.getActor(), h.getDetails()});
            rows++;
        }
        countLabel.setText(rows + " evenement(s) enregistre(s) — les plus recents en premier."
                + (model.isAdmin() ? "" : " Export CSV reserve au role administrateur."));
        boolean admin = model.isAdmin();
        exportHistory.setEnabled(admin);
        exportStats.setEnabled(admin);
    }

    /** Colonne Type coloree: alertes en rouge, resolutions en vert, le reste en bleu. */
    private static final class TypeRenderer extends Theme.StripeRenderer {
        @Override
        public java.awt.Component getTableCellRendererComponent(JTable t, Object value, boolean sel,
                                                                boolean focus, int row, int col) {
            java.awt.Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
            String s = String.valueOf(value);
            if (s.startsWith("ALERT") && !s.startsWith("ALERT_RESOLVED")) {
                setForeground(Theme.DANGER);
            } else if (s.startsWith("ALERT_RESOLVED") || s.startsWith("AGENT_ONLINE")) {
                setForeground(Theme.ACCENT);
            } else if (s.startsWith("RESERVATION") || s.startsWith("ARRIVAL")
                    || s.startsWith("DEPARTURE") || s.startsWith("CANCELLATION")) {
                setForeground(Theme.PRIMARY);
            } else {
                setForeground(Theme.MUTED);
            }
            return c;
        }
    }
}
