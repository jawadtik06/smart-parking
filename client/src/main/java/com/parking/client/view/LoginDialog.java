package com.parking.client.view;

import com.parking.client.controller.ClientController;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;

/**
 * Fenetre d'authentification implementee comme un JFrame (et non un JDialog):
 * evite le piege de focus des dialogues modaux sous XWayland/WSLg qui
 * empechait la saisie clavier dans les champs utilisateur et mot de passe.
 *
 * Le blocage jusqu'a l'authentification est assure par ClientMain qui attend
 * sur le flag {@link #isAuthenticated()} avant de poursuivre.
 */
public final class LoginDialog extends JFrame {

    private final JTextField userField = new JTextField(20);
    private final JPasswordField passField = new JPasswordField(20);
    private final JLabel errorLabel = new JLabel(" ");
    private final JButton loginButton = Theme.button("Se connecter", true);
    private final JButton quitButton = Theme.button("Quitter", false);

    private volatile boolean authenticated;
    private volatile boolean decided;

    public LoginDialog(ClientController controller) {
        super("Authentification — Gestion intelligente de parkings");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                doQuit();
            }
        });

        getContentPane().setBackground(Theme.BG);
        getContentPane().setLayout(new BorderLayout());

        // ---- Bandeau haut ----
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.PRIMARY);
        header.setPreferredSize(new Dimension(0, 68));
        header.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));
        JLabel appTitle = new JLabel("Gestion intelligente de parkings");
        appTitle.setForeground(Color.WHITE);
        appTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        header.add(appTitle, BorderLayout.CENTER);
        getContentPane().add(header, BorderLayout.NORTH);

        // ---- Formulaire ----
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG);
        form.setBorder(BorderFactory.createEmptyBorder(30, 60, 20, 60));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 18, 0);
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        JLabel sectionTitle = new JLabel("Connexion au serveur central");
        sectionTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        sectionTitle.setForeground(Theme.PRIMARY);
        form.add(sectionTitle, gbc);

        gbc.gridwidth = 1;
        gbc.insets = new Insets(0, 0, 6, 12);
        gbc.gridy = 1;
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.LINE_END;
        JLabel userLbl = new JLabel("Utilisateur :");
        userLbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        form.add(userLbl, gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.LINE_START;
        gbc.weightx = 1.0;
        userField.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        userField.setPreferredSize(new Dimension(220, 32));
        form.add(userField, gbc);

        gbc.gridy = 2;
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.LINE_END;
        gbc.weightx = 0;
        JLabel passLbl = new JLabel("Mot de passe :");
        passLbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        form.add(passLbl, gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.LINE_START;
        gbc.weightx = 1.0;
        passField.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        passField.setPreferredSize(new Dimension(220, 32));
        form.add(passField, gbc);

        gbc.gridy = 3;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(2, 0, 16, 0);
        errorLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        errorLabel.setForeground(Theme.MUTED);
        form.add(errorLabel, gbc);

        gbc.gridy = 4;
        gbc.insets = new Insets(0, 0, 0, 0);
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.NONE;
        JPanel btnRow = new JPanel();
        btnRow.setOpaque(false);
        btnRow.setBorder(BorderFactory.createEmptyBorder());
        loginButton.setPreferredSize(new Dimension(170, 36));
        quitButton.setPreferredSize(new Dimension(110, 36));
        btnRow.add(loginButton);
        btnRow.add(javax.swing.Box.createHorizontalStrut(10));
        btnRow.add(quitButton);
        form.add(btnRow, gbc);

        getContentPane().add(form, BorderLayout.CENTER);

        // ---- Actions ----
        loginButton.addActionListener(e -> attemptLogin(controller));
        quitButton.addActionListener(e -> doQuit());
        userField.addActionListener(e -> attemptLogin(controller));
        passField.addActionListener(e -> attemptLogin(controller));
        getRootPane().setDefaultButton(loginButton);

        // ---- Taille et position ----
        setMinimumSize(new Dimension(480, 340));
        pack();
        // Centrage manuel sur l'ecran (setLocationRelativeTo(null) fonctionne
        // mais un calcul explicite est plus fiable sous certains WM Wayland).
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setLocation((screen.width - getWidth()) / 2, (screen.height - getHeight()) / 2);

        // Focus garantit sur le champ utilisateur
        userField.requestFocus();
    }

    private void attemptLogin(ClientController controller) {
        final String username = userField.getText().trim();
        final char[] password = passField.getPassword();
        if (username.isEmpty() || password.length == 0) {
            showError("Saisissez l'identifiant et le mot de passe.");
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
                    authenticated = true;
                    decided = true;
                    setVisible(false);
                    dispose();
                } else {
                    String detail = controller.getLastLoginError();
                    showError(detail == null || detail.isBlank()
                            ? "Identifiants incorrects. Verifiez et reessayez."
                            : detail);
                    passField.setText("");
                    passField.requestFocusInWindow();
                }
            }
        }.execute();
    }

    private void doQuit() {
        authenticated = false;
        decided = true;
        setVisible(false);
        dispose();
    }

    private void setBusy(boolean busy) {
        loginButton.setEnabled(!busy);
        quitButton.setEnabled(!busy);
        userField.setEnabled(!busy);
        passField.setEnabled(!busy);
        setCursor(busy ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
        if (busy) {
            errorLabel.setForeground(Theme.MUTED);
            errorLabel.setText("Connexion en cours...");
        }
    }

    private void showError(String msg) {
        errorLabel.setForeground(Theme.DANGER);
        errorLabel.setText(msg);
    }

    /** Attend que l'utilisateur ait valide ou annule (pompage partage: voir ModalEventPump). */
    public void showAndWait() {
        setVisible(true);
        ModalEventPump.pump(() -> decided);
    }

    public boolean isAuthenticated() {
        return authenticated;
    }
}
