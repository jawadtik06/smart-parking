package com.parking.client.view;

import com.parking.client.model.ClientModel;
import com.parking.client.view.ui.RoadSign;
import com.parking.client.view.ui.Text;
import com.parking.client.view.ui.Theme;
import com.parking.common.dto.AlertDto;

import javax.swing.DefaultListModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.Icon;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListCellRenderer;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;

/** Liste d'alertes partagee par le tableau de bord et la vue Alertes. */
final class AlertList extends JList<AlertDto> {

    static final int ROW_HEIGHT = 60;

    private final DefaultListModel<AlertDto> items = new DefaultListModel<>();
    private final transient ClientModel model;

    AlertList(ClientModel model) {
        this.model = model;
        setModel(items);
        setFixedCellHeight(ROW_HEIGHT);
        setCellRenderer(new Row());
        getAccessibleContext().setAccessibleName("Alertes actives");
        // Liste de consultation: rien a selectionner, le clavier sert au defilement.
        setSelectionModel(new DefaultListSelectionModel() {
            @Override
            public void setSelectionInterval(int a, int b) {
                // sans effet
            }

            @Override
            public void addSelectionInterval(int a, int b) {
                // sans effet
            }
        });
    }

    /** Affiche les alertes, la plus recente en premier. */
    void setAlerts(List<AlertDto> alerts) {
        items.clear();
        for (int i = alerts.size() - 1; i >= 0; i--) {
            items.addElement(alerts.get(i));
        }
    }

    static Icon icon(AlertDto a, int size) {
        RoadSign sign = switch (String.valueOf(a.getAlertType())) {
            case "PARKING_FULL" -> RoadSign.NO_ENTRY;
            case "AGENT_OFFLINE" -> RoadSign.OFFLINE;
            default -> RoadSign.WARNING;
        };
        return sign.icon(size);
    }

    private final class Row extends JPanel implements ListCellRenderer<AlertDto> {

        private transient AlertDto alert;

        @Override
        public Component getListCellRendererComponent(JList<? extends AlertDto> list, AlertDto value,
                                                      int index, boolean selected, boolean focus) {
            alert = value;
            getAccessibleContext().setAccessibleName(Labels.alert(value.getAlertType()) + ", "
                    + model.parkingName(value.getParkingId()) + ", " + value.getMessage());
            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = Text.prepare(graphics);
            int w = getWidth();
            int h = getHeight();
            g.setColor(Theme.PAPER);
            g.fillRect(0, 0, w, h);
            g.setColor(Theme.RULE);
            g.fillRect(0, h - 1, w, 1);
            icon(alert, 24).paintIcon(this, g, 2, 17);

            Font strong = Theme.semibold(14);
            Font plain = Theme.text(14);
            String since = "Depuis " + Labels.time(alert.getTimestamp());
            float sinceX = w - 12 - Text.width(plain, since);
            g.setColor(Theme.INK_SOFT);
            Text.draw(g, plain, since, sinceX, 25);

            float x = 42;
            String kind = Labels.alert(alert.getAlertType());
            String name = model.parkingName(alert.getParkingId());
            g.setColor(Theme.INK);
            Text.draw(g, strong, Text.clip(strong, name, sinceX - x - 20), x, 25);
            g.setColor(Theme.INK_SOFT);
            String text = kind + ". " + Labels.alertMessage(alert);
            Text.draw(g, plain, Text.clip(plain, text, w - x - 12), x, 46);
            g.dispose();
        }
    }
}
