package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.AlertDto;
import com.parking.common.dto.ParkingStatusDto;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListModel;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tableau de bord: indicateurs cles, recherche filtree, etat des parkings
 * et alertes actives. La selection d'une ligne survit aux rafraichissements
 * periodiques: la ligne est identifiee par l'identifiant du parking et
 * reselectionnee apres reconstruction du tableau.
 */
public final class DashboardPanel extends JPanel implements ClientModel.Listener {

    private final ClientController controller;
    private final ClientModel model;

    private final JTextField queryField = new JTextField(16);
    private final JTextField cityField = new JTextField(12);
    private final JCheckBox onlyAvailable = new JCheckBox("Disponibles uniquement");
    private final DefaultTableModel tableModel = new DefaultTableModel(
            new Object[]{"Parking", "Nom", "Ville", "Total", "Occupees", "Reservees", "Disponibles",
                    "Taux", "Agent", "Dernier message"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int columnIndex) {
            return columnIndex >= 3 && columnIndex <= 6 ? Integer.class : Object.class;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final Theme.KpiCard parkingsCard = new Theme.KpiCard("Parkings suivis", Theme.PRIMARY);
    private final Theme.KpiCard totalCard = new Theme.KpiCard("Places totales", Theme.PRIMARY);
    private final Theme.KpiCard freeCard = new Theme.KpiCard("Places disponibles", Theme.ACCENT);
    private final Theme.KpiCard rateCard = new Theme.KpiCard("Occupation globale", Theme.WARNING);
    private final DefaultListModel<String> alertModel = new DefaultListModel<>();
    private final JList<String> alertList = new JList<>(alertModel);
    private final Map<String, ParkingStatusDto> rowsById = new HashMap<>();
    private final JLabel detailLabel = new JLabel("Selectionnez un parking dans le tableau pour afficher son detail.");
    private final JLabel reserveHint = new JLabel(" ");
    private javax.swing.JButton reserveButton;

    public DashboardPanel(ClientController controller, ClientModel model) {
        this.controller = controller;
        this.model = model;
        model.addListener(this);
        setBackground(Theme.BG);
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        add(buildHeader(), BorderLayout.NORTH);

        // Centre: le tableau occupe l'espace restant; le bas (detail + alertes)
        // est separe par un diviseur glissant pour que l'utilisateur puisse
        // ajuster librement la hauteur de chaque section.
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, true,
                buildTableCard(), buildBottomRow());
        split.setResizeWeight(0.55);          // 55 % pour le tableau, 45 % pour le bas
        split.setDividerSize(7);
        split.setContinuousLayout(true);
        split.setOpaque(false);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(split, BorderLayout.CENTER);

        wireActions();
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(10, 12));
        header.setOpaque(false);

        JPanel kpis = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        kpis.setOpaque(false);
        kpis.add(parkingsCard);
        kpis.add(totalCard);
        kpis.add(freeCard);
        kpis.add(rateCard);

        JPanel filters = Theme.card(0, 0, 0, 0);
        filters.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 8));
        filters.add(Theme.strongLabel("Recherche:", Theme.TEXT));
        filters.add(queryField);
        filters.add(Theme.strongLabel("Ville:", Theme.TEXT));
        filters.add(cityField);
        filters.add(onlyAvailable);
        filters.add(Box.createHorizontalStrut(12));
        javax.swing.JButton searchButton = Theme.button("Filtrer", true);
        javax.swing.JButton resetButton = Theme.button("Reinitialiser", false);
        javax.swing.JButton refreshButton = Theme.button("Actualiser", false);
        reserveButton = Theme.button("Reserver une place", true);
        filters.add(searchButton);
        filters.add(resetButton);
        filters.add(refreshButton);
        filters.add(reserveButton);

        header.add(kpis, BorderLayout.NORTH);
        header.add(filters, BorderLayout.CENTER);

        searchButton.addActionListener(e ->
                controller.search(queryField.getText(), cityField.getText(), onlyAvailable.isSelected()));
        resetButton.addActionListener(e -> {
            queryField.setText("");
            cityField.setText("");
            onlyAvailable.setSelected(false);
            controller.clearSearch();
        });
        refreshButton.addActionListener(e -> controller.refreshAll());
        reserveButton.addActionListener(e -> reserveSelected());
        // La touche Entree dans les champs lance la recherche.
        java.util.function.Consumer<javax.swing.JTextField> enterSearch =
                f -> f.addActionListener(e -> controller.search(
                        queryField.getText(), cityField.getText(), onlyAvailable.isSelected()));
        enterSearch.accept(queryField);
        enterSearch.accept(cityField);
        return header;
    }

    private JPanel buildTableCard() {
        Theme.styleTable(table);
        table.getColumnModel().getColumn(3).setCellRenderer(new Theme.StripeRenderer(SwingConstants.RIGHT));
        table.getColumnModel().getColumn(4).setCellRenderer(new Theme.StripeRenderer(SwingConstants.RIGHT));
        table.getColumnModel().getColumn(5).setCellRenderer(new Theme.StripeRenderer(SwingConstants.RIGHT));
        table.getColumnModel().getColumn(6).setCellRenderer(new Theme.StripeRenderer(SwingConstants.RIGHT));
        table.getColumnModel().getColumn(7).setCellRenderer(new Theme.RateRenderer());
        table.getColumnModel().getColumn(8).setCellRenderer(new AgentStatusRenderer());

        JScrollPane scroll = new JScrollPane(table);
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));

        JPanel card = Theme.card(6, 6, 6, 6);
        card.setLayout(new BorderLayout(0, 6));
        card.add(scroll, BorderLayout.CENTER);
        // No reserveHint here — it lives in buildBottomRow() to avoid adding
        // the same component instance to two containers.
        return card;
    }

    private JPanel buildBottomRow() {
        // ---- Detail du parking selectionne ----
        JPanel detail = Theme.card(10, 14, 10, 14);
        detail.setLayout(new BorderLayout(0, 8));
        detail.add(Theme.strongLabel("Detail du parking selectionne", Theme.PRIMARY), BorderLayout.NORTH);
        detailLabel.setVerticalAlignment(javax.swing.SwingConstants.TOP);
        detailLabel.setText("Selectionnez un parking dans le tableau pour afficher son detail.");
        JScrollPane detailScroll = new JScrollPane(detailLabel);
        detailScroll.setBorder(BorderFactory.createEmptyBorder());
        detailScroll.getViewport().setBackground(Theme.SURFACE);
        detail.add(detailScroll, BorderLayout.CENTER);

        // ---- Alertes actives ----
        JPanel alerts = Theme.card(10, 14, 10, 14);
        alerts.setLayout(new BorderLayout(0, 8));
        alerts.add(Theme.strongLabel("Alertes actives", Theme.DANGER), BorderLayout.NORTH);
        alertList.setCellRenderer(new AlertRenderer());
        alertList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        alertList.setBackground(Theme.SURFACE);
        alertList.setFixedCellHeight(30);
        JScrollPane alertScroll = new JScrollPane(alertList);
        alertScroll.setBorder(BorderFactory.createEmptyBorder());
        alertScroll.getViewport().setBackground(Theme.SURFACE);
        alerts.add(alertScroll, BorderLayout.CENTER);

        // Les deux panneaux cote a cote avec diviseur glissant
        JSplitPane hSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, true, detail, alerts);
        hSplit.setResizeWeight(0.5);
        hSplit.setDividerSize(6);
        hSplit.setContinuousLayout(true);
        hSplit.setOpaque(false);
        hSplit.setBorder(BorderFactory.createEmptyBorder());

        // reserveHint est place uniquement ici (dans la section basse),
        // pas dans buildTableCard(), pour eviter d'ajouter le meme composant
        // a deux conteneurs differents.
        JPanel wrapper = new JPanel(new BorderLayout(0, 6));
        wrapper.setOpaque(false);
        reserveHint.setForeground(Theme.MUTED);
        reserveHint.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));
        wrapper.add(reserveHint, BorderLayout.NORTH);
        wrapper.add(hSplit, BorderLayout.CENTER);
        // Hauteur minimale confortable pour les deux panneaux
        wrapper.setMinimumSize(new Dimension(0, 180));
        wrapper.setPreferredSize(new Dimension(0, 220));
        return wrapper;
    }

    private void wireActions() {
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateDetail();
            }
        });
        // Double-clic sur une ligne = reservation immediate (avec confirmation).
        MouseAdapter adapter = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    reserveSelected();
                }
            }
        };
        table.addMouseListener(adapter);
    }

    /** Reserve le parking selectionne, avec confirmation et controle de disponibilite. */
    private void reserveSelected() {
        ParkingStatusDto selected = selectedParking();
        if (selected == null) {
            JOptionPane.showMessageDialog(this,
                    "Selectionnez d'abord un parking dans le tableau.",
                    "Aucune selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!"ONLINE".equals(selected.getAgentStatus())) {
            // Pre-controle sur un cliché potentiellement obsolete: le serveur
            // reste l'autorite finale, on propose donc de tenter l'operation.
            int retry = JOptionPane.showConfirmDialog(this,
                    "L'agent du parking " + selected.getParkingId()
                            + " apparait hors ligne (etat potentiellement obsolete).\n"
                            + "Tenter la reservation quand meme ?",
                    "Agent apparemment indisponible", JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (retry != JOptionPane.YES_OPTION) {
                return;
            }
        }
        if (selected.getAvailablePlaces() <= 0) {
            // Cliche potentiellement obsolete: le serveur revalide de toute facon.
            int retryFull = JOptionPane.showConfirmDialog(this,
                    "Aucune place disponible dans " + selected.getParkingId()
                            + " selon les dernieres donnees recues.\n"
                            + "Tenter la reservation quand meme ?",
                    "Parking complet", JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (retryFull != JOptionPane.YES_OPTION) {
                return;
            }
        }
        int choice = JOptionPane.showConfirmDialog(this,
                String.format("Reserver automatiquement une place dans %s (%s, %s) ?%n"
                                + "%d place(s) disponible(s).",
                        selected.getParkingId(), selected.getName(), selected.getCity(),
                        selected.getAvailablePlaces()),
                "Confirmation de reservation", JOptionPane.OK_CANCEL_OPTION);
        if (choice == JOptionPane.OK_OPTION) {
            controller.reserve(selected.getParkingId());
        }
    }

    private ParkingStatusDto selectedParking() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        String parkingId = (String) tableModel.getValueAt(modelRow, 0);
        return rowsById.get(parkingId);
    }

    @Override
    public void modelUpdated() {
        rebuildTable();
        updateKpis();
        updateDetail();
        rebuildAlerts();
        revalidate();
        repaint();
    }

    /** Reconstruit le tableau en conservant la selection courante (par identifiant). */
    private void rebuildTable() {
        String previousSelection = selectedRowId();
        tableModel.setRowCount(0);
        rowsById.clear();
        for (ParkingStatusDto p : model.getParkings()) {
            rowsById.put(p.getParkingId(), p);
            tableModel.addRow(new Object[]{
                    p.getParkingId(), p.getName(), p.getCity(),
                    p.getTotalPlaces(), p.getOccupiedPlaces(), p.getReservedPlaces(),
                    p.getAvailablePlaces(),
                    String.format("%.0f%%", p.getOccupancyRate() * 100),
                    p.getAgentStatus(), p.getLastSeen()});
        }
        restoreSelection(previousSelection);
    }

    private String selectedRowId() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return null;
        }
        return (String) tableModel.getValueAt(table.convertRowIndexToModel(viewRow), 0);
    }

    private void restoreSelection(String parkingId) {
        if (parkingId == null) {
            updateReserveState(null);
            return;
        }
        for (int viewRow = 0; viewRow < table.getRowCount(); viewRow++) {
            if (parkingId.equals(tableModel.getValueAt(table.convertRowIndexToModel(viewRow), 0))) {
                table.setRowSelectionInterval(viewRow, viewRow);
                updateReserveState(rowsById.get(parkingId));
                return;
            }
        }
        updateReserveState(null);
    }

    private void updateKpis() {
        List<ParkingStatusDto> parkings = model.getParkings();
        int total = 0;
        int occupied = 0;
        int available = 0;
        for (ParkingStatusDto p : parkings) {
            total += p.getTotalPlaces();
            occupied += p.getOccupiedPlaces();
            available += p.getAvailablePlaces();   // utilise le champ DTO authoritative
        }
        parkingsCard.setValue(String.valueOf(parkings.size()));
        totalCard.setValue(String.valueOf(total));
        freeCard.setValue(String.valueOf(available));
        rateCard.setValue(total == 0 ? "-" : String.format("%.0f%%", occupied * 100.0 / total));
    }

    private void updateDetail() {
        ParkingStatusDto p = selectedParking();
        if (p == null) {
            detailLabel.setForeground(Theme.MUTED);
            detailLabel.setText("<html><i>Selectionnez un parking dans le tableau pour afficher son detail.</i></html>");
        } else {
            detailLabel.setForeground(Theme.TEXT);
            String agentColor = "ONLINE".equals(p.getAgentStatus()) ? "#1B7F4B" : "#C62828";
            int rate = (int) Math.round(p.getOccupancyRate() * 100);
            String rateColor = rate >= 80 ? "#C62828" : rate >= 50 ? "#B26A00" : "#1B7F4B";
            detailLabel.setText(String.format(
                    "<html>"
                    + "<b style='font-size:13px;color:#0F4C81;'>%s — %s</b><br>"
                    + "<span style='color:#5B6770;'>%s</span><br><br>"
                    + "<table cellspacing='8'>"
                    + "<tr><td><b>Places totales</b></td><td>%d</td>"
                    + "    <td><b>Occupees</b></td><td>%d</td></tr>"
                    + "<tr><td><b>Reservees</b></td><td>%d</td>"
                    + "    <td><b>Disponibles</b></td><td>%d</td></tr>"
                    + "<tr><td><b>Taux d'occupation</b></td>"
                    + "    <td><b><span style='color:%s;'>%d%%</span></b></td>"
                    + "    <td><b>Agent</b></td>"
                    + "    <td><b><span style='color:%s;'>%s</span></b></td></tr>"
                    + "<tr><td><b>Dernier message</b></td><td colspan='3'>%s</td></tr>"
                    + "</table>"
                    + "</html>",
                    p.getParkingId(), p.getName(), p.getCity(),
                    p.getTotalPlaces(), p.getOccupiedPlaces(),
                    p.getReservedPlaces(), p.getAvailablePlaces(),
                    rateColor, rate,
                    agentColor, p.getAgentStatus(),
                    p.getLastSeen()));
        }
        updateReserveState(p);
    }

    private void updateReserveState(ParkingStatusDto p) {
        reserveHint.setText(p == null
                ? "Astuce: double-cliquez sur un parking pour reserver une place."
                : String.format("Selection: %s — %d place(s) disponible(s). Double-cliquez pour reserver.",
                p.getParkingId(), p.getAvailablePlaces()));
    }

    private void rebuildAlerts() {
        alertModel.clear();
        List<AlertDto> alerts = model.getAlerts();
        if (alerts.isEmpty()) {
            alertModel.addElement("Aucune alerte active. Le systeme fonctionne normalement.");
        } else {
            for (AlertDto a : alerts) {
                alertModel.addElement(String.format("[%s] %s — %s (%s)",
                        a.getAlertType(), a.getParkingId(), a.getMessage(), a.getTimestamp()));
            }
        }
    }

    /** Cellule "Agent": pastille texte coloree selon l'etat en ligne. */
    private static final class AgentStatusRenderer extends Theme.StripeRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean sel, boolean focus,
                                                       int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
            boolean online = "ONLINE".equals(value);
            setText(online ? "\u25CF En ligne" : "\u25CF Hors ligne");
            setForeground(online ? Theme.ACCENT : Theme.DANGER);
            return c;
        }
    }

    /** Ligne d'alerte coloree selon la gravite du type. */
    private static final class AlertRenderer extends javax.swing.DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                      boolean sel, boolean focus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, sel, focus);
            String text = String.valueOf(value);
            label.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            if (text.startsWith("Aucune")) {
                label.setForeground(Theme.MUTED);
            } else {
                boolean serious = text.contains("AGENT_OFFLINE") || text.contains("PARKING_FULL")
                        || text.contains("ANOMALY");
                label.setForeground(serious ? Theme.DANGER : Theme.WARNING);
                label.setFont(label.getFont().deriveFont(Font.BOLD, serious ? 12f : 12f));
            }
            return label;
        }
    }
}
