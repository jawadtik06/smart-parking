package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.common.dto.AlertDto;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Color;

/** Vue dediee aux alertes (seuil, parkings complets, agents indisponibles, anomalies). */
public final class AlertsPanel extends JPanel implements ClientModel.Listener {

    private final transient ClientController controller;
    private final transient ClientModel model;
    private final DefaultListModel<String> listModel = new DefaultListModel<>();
    private final JList<String> list = new JList<>(listModel);

    public AlertsPanel(ClientController controller, ClientModel model) {
        this.controller = controller;
        this.model = model;
        model.addListener(this);
        setLayout(new BorderLayout(8, 8));

        JButton refresh = new JButton("Actualiser");
        JPanel top = new JPanel();
        top.add(refresh);
        top.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        add(top, BorderLayout.NORTH);

        list.setForeground(new Color(0xB00020));
        list.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        add(new JScrollPane(list), BorderLayout.CENTER);

        refresh.addActionListener(e -> controller.refreshAll());
    }

    @Override
    public void modelUpdated() {
        listModel.clear();
        if (model.getAlerts().isEmpty()) {
            listModel.addElement("Aucune alerte active.");
        } else {
            for (AlertDto a : model.getAlerts()) {
                listModel.addElement(String.format("[%s] %s - %s (%s)",
                        a.getTimestamp(), a.getAlertType(), a.getMessage(), a.getParkingId()));
            }
        }
    }
}
