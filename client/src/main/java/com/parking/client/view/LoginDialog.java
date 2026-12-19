package com.parking.client.view;

import com.parking.client.controller.ClientController;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;

/** Fenetre d'authentification (roles administrateur / utilisateur). */
public final class LoginDialog extends JDialog {

    private final JTextField userField = new JTextField(14);
    private final JPasswordField passField = new JPasswordField(14);
    private boolean authenticated;

    public LoginDialog(Window owner, ClientController controller) {
        super(owner, "Authentification - Gestion intelligente de parkings", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setLayout(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.gridx = 0;
        gbc.gridy = 0;
        add(new JLabel("Utilisateur:"), gbc);
        gbc.gridx = 1;
        add(userField, gbc);
        gbc.gridx = 0;
        gbc.gridy = 1;
        add(new JLabel("Mot de passe:"), gbc);
        gbc.gridx = 1;
        add(passField, gbc);

        JButton loginButton = new JButton("Se connecter");
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        add(loginButton, gbc);

        loginButton.addActionListener(e -> {
            if (controller.login(userField.getText().trim(), passField.getPassword())) {
                authenticated = true;
                dispose();
            } else {
                JOptionPane.showMessageDialog(this,
                        "Identifiants invalides.", "Connexion refusee", JOptionPane.ERROR_MESSAGE);
            }
        });
        getRootPane().setDefaultButton(loginButton);
        ((JPanel) getContentPane()).setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        setPreferredSize(new Dimension(340, 190));
        pack();
        setLocationRelativeTo(owner);
    }

    public boolean isAuthenticated() {
        return authenticated;
    }
}
