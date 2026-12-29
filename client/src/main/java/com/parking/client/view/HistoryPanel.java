package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.model.ClientModel;
import com.parking.client.view.ui.RowsTable;
import com.parking.client.view.ui.RowsTable.Column;
import com.parking.client.view.ui.Sheet;
import com.parking.client.view.ui.Stack;
import com.parking.client.view.ui.Theme;
import com.parking.common.dto.HistoryEntryDto;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.io.File;

/** Historique des operations et evenements, avec export CSV (admin). */
public final class HistoryPanel extends JPanel implements ClientModel.Listener {

    private final transient ClientController controller;
    private final transient ClientModel model;
    private final JLabel summary = Theme.soft(" ");
    private final JPanel exports = new JPanel();
    private final RowsTable<HistoryEntryDto> table;

    public HistoryPanel(ClientController controller, ClientModel model) {
        super(new BorderLayout(0, 20));
        this.controller = controller;
        this.model = model;
        setBorder(Theme.pad(24, Theme.PAGE, 24, Theme.PAGE));

        Stack titles = new Stack();
        titles.append(Theme.headline("Historique"), 0);
        titles.append(summary, 2);
        JButton history = Theme.button("Exporter l'historique", Theme.Kind.SECONDARY);
        JButton statistics = Theme.button("Exporter les statistiques", Theme.Kind.SECONDARY);
        exports.setLayout(new BoxLayout(exports, BoxLayout.X_AXIS));
        exports.add(history);
        exports.add(Box.createHorizontalStrut(10));
        exports.add(statistics);
        JPanel top = new JPanel(new BorderLayout());
        top.add(titles, BorderLayout.CENTER);
        top.add(exports, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        table = new RowsTable<>(
                h -> h.getTimestamp() + h.getType() + h.getParkingId(),
                new Column<HistoryEntryDto>("Heure", 105, h -> Labels.time(h.getTimestamp()))
                        .orderBy(h -> String.valueOf(h.getTimestamp())).soft(),
                new Column<HistoryEntryDto>("Événement", 175, h -> Labels.event(h.getType()))
                        .strong().color(h -> color(h.getType())),
                new Column<HistoryEntryDto>("Parking", 210, h -> model.parkingName(h.getParkingId())),
                new Column<HistoryEntryDto>("Auteur", 100, h -> Labels.actor(h.getActor())),
                new Column<HistoryEntryDto>("Détail", 440, h -> String.valueOf(h.getDetails())).soft());
        table.getAccessibleContext().setAccessibleName("Historique");
        add(Theme.scroll(table), BorderLayout.CENTER);

        history.addActionListener(e -> chooseFile(false));
        statistics.addActionListener(e -> chooseFile(true));
        model.addListener(this);
    }

    private void chooseFile(boolean statistics) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(statistics ? "statistiques.csv" : "historique.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        if (file.exists()) {
            Sheet.ask(this, new Sheet.Request("Remplacer " + file.getName() + " ?",
                    "Un fichier de ce nom existe déjà dans ce dossier. Son contenu sera perdu.",
                    "Remplacer", Theme.Kind.DANGER, "Annuler",
                    () -> controller.exportCsv(file, statistics), () -> { }));
        } else {
            controller.exportCsv(file, statistics);
        }
    }

    @Override
    public void modelUpdated() {
        table.setRows(model.getHistory());
        summary.setText(Labels.count(model.getHistory().size(), "événement", "événements")
                + ", les plus récents en premier."
                + (model.isAdmin() ? "" : " L'export CSV est réservé aux administrateurs."));
        exports.setVisible(model.isAdmin());
    }

    /** Rouge pour ce qui demande une attention, vert pour un retour a la normale. */
    private static Color color(String type) {
        return switch (String.valueOf(type)) {
            case "ALERT", "AGENT_OFFLINE", "UNKNOWN_AGENT", "EVENT_FULL", "EVENT_ANOMALY" -> Theme.FULL;
            case "ALERT_RESOLVED", "AGENT_ONLINE", "EVENT_AVAILABLE" -> Theme.FREE;
            default -> Theme.INK;
        };
    }
}
