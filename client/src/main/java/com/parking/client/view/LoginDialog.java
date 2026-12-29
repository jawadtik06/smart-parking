package com.parking.client.view;

import com.parking.client.controller.ClientController;
import com.parking.client.view.ui.Theme;

import javax.swing.JButton;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.Cursor;

/** Fenetre d'authentification; ClientMain attend sa fermeture avant d'ouvrir la session. */
public final class LoginDialog extends GateWindow {

    private final JTextField userField = new JTextField(20);
    private final JPasswordField passField = new JPasswordField(20);
    private final JButton loginButton = Theme.button("Se connecter", Theme.Kind.PRIMARY);
    private final JButton quitButton = Theme.button("Quitter", Theme.Kind.QUIET);

    public LoginDialog(ClientController controller) {
        super("Connexion, Gestion intelligente de parkings", true, "Connexion");
        addField("Utilisateur", userField, 22);
        addField("Mot de passe", passField, 16);
        addMessage(12);
        loginButton.addActionListener(e -> attemptLogin(controller));
        finish(loginButton, quitButton, userField);
    }

    private void attemptLogin(ClientController controller) {
        final String username = userField.getText().trim();
        final char[] password = passField.getPassword();
        if (username.isEmpty() || password.length == 0) {
            setMessage("Saisissez l'utilisateur et le mot de passe.", Theme.FULL);
            (username.isEmpty() ? userField : passField).requestFocusInWindow();
            return;
        }
        setBusy(true);
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                return controller.login(username, password);
            }

            @Override
            protected void done() {
                boolean ok;
                try {
                    ok = get();
                } catch (Exception ex) {
                    ok = false;
                }
                setBusy(false);
                if (ok) {
                    decide(true);
                } else {
                    String detail = controller.getLastLoginError();
                    setMessage(detail == null || detail.isBlank()
                            ? "Nom d'utilisateur ou mot de passe incorrect." : detail, Theme.FULL);
                    passField.setText("");
                    passField.requestFocusInWindow();
                }
            }
        }.execute();
    }

    private void setBusy(boolean busy) {
        loginButton.setEnabled(!busy);
        quitButton.setEnabled(!busy);
        userField.setEnabled(!busy);
        passField.setEnabled(!busy);
        setCursor(Cursor.getPredefinedCursor(busy ? Cursor.WAIT_CURSOR : Cursor.DEFAULT_CURSOR));
        if (busy) {
            setMessage("Connexion en cours\u2026", Theme.INK_SOFT);
        }
    }

    public boolean isAuthenticated() {
        return accepted();
    }
}
