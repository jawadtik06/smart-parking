package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.AlertDto;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;                                                                  
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

/** Vue dediee aux alertes (seuil, parkings complets, agents indisponibles, anomalies). */
public final class AlertsPanel extends JPanel implements ClientModel.Listener {

    private final transient ClientController controller;
    private final transient ClientModel model;
    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> list = new JList<>(listModel);
    private final JLabel countLabel = new JLabel("0 alerte");

    public AlertsPanel(ClientController controller, ClientModel model) {
        this.controller = controller;
        this.model = model;
        model.addListener(this);
        setBackground(Theme.BG);
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        JPanel top = Theme.card(8, 10, 8, 10);
        top.setLayout(new BorderLayout(10, 4));
        top.add(Theme.strongLabel("Alertes du systeme", Theme.PRIMARY), BorderLayout.NORTH);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        javax.swing.JButton refresh = Theme.button("Actualiser", false);
        buttons.add(refresh);
        top.add(buttons, BorderLayout.CENTER);
        top.add(countLabel, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        list.setCellRenderer(new AlertRenderer());
        list.setBackground(Theme.SURFACE);
        JScrollPane scroll = new JScrollPane(list);
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.LINE));
        JPanel card = Theme.card(6, 6, 6, 6);
        card.setLayout(new BorderLayout());
        card.add(scroll, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(0, 0));
        add(card, BorderLayout.CENTER);

        refresh.addActionListener(e -> controller.refreshAll());
    }

    @Override
    public void modelUpdated() {
        listModel.clear();
        int count = 0;
        if (model.getAlerts().isEmpty()) {
            listModel.addElement("Aucune alerte active. Le systeme fonctionne normalement.");
        } else {
            for (AlertDto a : model.getAlerts()) {
                listModel.addElement(String.format("[%s] %s — %s (%s)",
                        a.getAlertType(), a.getParkingId(), a.getMessage(), a.getTimestamp()));
                count++;
            }
        }
        countLabel.setText(count + " alerte(s) active(s).");
    }

    /** Ligne coloree selon la gravite: rouge pour les problemes, orange pour les seuils. */
    private static final class AlertRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                      boolean selected, boolean focused) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
            String text = String.valueOf(value);
            label.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            label.setFont(label.getFont().deriveFont(Font.PLAIN, 13f));
            if (text.startsWith("Aucune")) {
                label.setForeground(Theme.ACCENT);
            } else if (text.contains("AGENT_OFFLINE") || text.contains("PARKING_FULL")
                    || text.contains("ANOMALY")) {
                label.setForeground(Theme.DANGER);
                label.setFont(label.getFont().deriveFont(Font.BOLD, 13f));
            } else if (text.contains("AGENT_ONLINE")) {
                label.setForeground(Theme.ACCENT);
            } else {
                label.setForeground(Theme.WARNING);
            }
            return label;
        }
    }
}
