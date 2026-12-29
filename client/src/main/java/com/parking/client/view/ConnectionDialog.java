package com.parking.client.view;

import com.parking.client.view.ui.Theme;

import javax.swing.JButton;
import javax.swing.JTextField;

/** Adresse du serveur central, demandee lorsque le registre RMI est injoignable. */
public final class ConnectionDialog extends GateWindow {

    private static final int DEFAULT_PORT = 1099;

    private final JTextField hostField;
    private final JTextField portField;

    public ConnectionDialog(String host, int port, String reason) {
        super("Serveur injoignable, Gestion intelligente de parkings", false, "Serveur injoignable");
        hostField = new JTextField(host, 20);
        portField = new JTextField(String.valueOf(port), 6);
        addMessage(10);
        setMessage(reason, Theme.INK_SOFT);
        addField("Adresse du serveur", hostField, 20);
        addField("Port RMI", portField, 16);
        JButton retry = Theme.button("Réessayer", Theme.Kind.PRIMARY);
        retry.addActionListener(e -> decide(true));
        finish(retry, Theme.button("Quitter", Theme.Kind.QUIET), hostField);
        hostField.selectAll();
    }

    public boolean isConfirmed() {
        return accepted();
    }

    public String getHost() {
        String h = hostField.getText().trim();
        return h.isEmpty() ? "localhost" : h;
    }

    public int getPort() {
        try {
            return Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            return DEFAULT_PORT;
        }
    }
}
