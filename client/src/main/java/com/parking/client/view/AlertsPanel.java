package com.parking.client.view;

import com.parking.client.model.ClientModel;
import com.parking.client.view.ui.Stack;
import com.parking.client.view.ui.Theme;
import com.parking.common.dto.AlertDto;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.util.List;

/** Vue dediee aux alertes (seuil, parkings complets, agents indisponibles, anomalies). */
public final class AlertsPanel extends JPanel implements ClientModel.Listener {

    private final transient ClientModel model;
    private final JLabel headline = Theme.headline(" ");
    private final JLabel summary = Theme.soft(" ");
    private final AlertList list;
    private final JScrollPane scroll;

    public AlertsPanel(ClientModel model) {
        super(new BorderLayout(0, 20));
        this.model = model;
        this.list = new AlertList(model);
        this.scroll = Theme.scroll(list);
        setBorder(Theme.pad(24, Theme.PAGE, 24, Theme.PAGE));
        Stack top = new Stack();
        top.append(headline, 0);
        top.append(summary, 2);
        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        model.addListener(this);
    }

    @Override
    public void modelUpdated() {
        List<AlertDto> alerts = model.getAlerts();
        list.setAlerts(alerts);
        scroll.setVisible(!alerts.isEmpty());
        if (alerts.isEmpty()) {
            headline.setText("Aucune alerte active");
            summary.setText("Les dépassements de seuil, les parkings complets, les agents hors ligne "
                    + "et les anomalies de capteur s'affichent ici.");
        } else {
            headline.setText(Labels.count(alerts.size(), "alerte active", "alertes actives"));
            summary.setText("Une alerte disparaît d'elle-même lorsque la situation revient à la normale.");
        }
    }
}
