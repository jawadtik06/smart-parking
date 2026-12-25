package com.parking.client.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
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
 * Fenetre de configuration de la connexion au serveur central, presentee
 * lorsque le registry RMI est injoignable. Implementee comme un JFrame
 * (meme raison que LoginDialog: eviter le piege de focus des JDialog modaux
 * sous XWayland).
 */
public final class ConnectionDialog extends JFrame {

    private final JTextField hostField;
    private final JTextField portField;
    private final JLabel errorLabel = new JLabel(" ");
    private volatile boolean confirmed;
    private volatile boolean decided;

    public ConnectionDialog(String host, int port, String reason) {
        super("Connexion — Gestion intelligente de parkings");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                doQuit();
            }
        });

        hostField = new JTextField(host, 18);
        portField = new JTextField(String.valueOf(port), 6);

        getContentPane().setBackground(Theme.BG);
        getContentPane().setLayout(new BorderLayout());

        // ---- Bandeau haut ----
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.DANGER);
        header.setPreferredSize(new Dimension(0, 68));
        header.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 20));
        JLabel appTitle = new JLabel("Serveur central injoignable");
        appTitle.setForeground(Color.WHITE);
        appTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        header.add(appTitle, BorderLayout.CENTER);
        getContentPane().add(header, BorderLayout.NORTH);

        // ---- Formulaire ----
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG);
        form.setBorder(BorderFactory.createEmptyBorder(26, 50, 20, 50));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(0, 0, 14, 0);
        JLabel sectionTitle = new JLabel("Parametres de connexion RMI");
        sectionTitle.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        sectionTitle.setForeground(Theme.PRIMARY);
        form.add(sectionTitle, gbc);

        gbc.gridy = 1;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(0, 0, 16, 0);
        errorLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        setReason(reason);
        form.add(errorLabel, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 2;
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.LINE_END;
        gbc.insets = new Insets(0, 0, 10, 12);
        gbc.weightx = 0;
        JLabel hostLbl = new JLabel("Hote du serveur :");
        hostLbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        form.add(hostLbl, gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.LINE_START;
        gbc.weightx = 1.0;
        hostField.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        hostField.setPreferredSize(new Dimension(200, 32));
        form.add(hostField, gbc);

        gbc.gridy = 3;
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.LINE_END;
        gbc.weightx = 0;
        JLabel portLbl = new JLabel("Port RMI :");
        portLbl.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        form.add(portLbl, gbc);

        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.LINE_START;
        gbc.weightx = 1.0;
        portField.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        portField.setPreferredSize(new Dimension(80, 32));
        form.add(portField, gbc);

        gbc.gridy = 4;
        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(20, 0, 0, 0);
        JPanel btnRow = new JPanel();
        btnRow.setOpaque(false);
        JButton retry = Theme.button("Se connecter", true);
        JButton quit = Theme.button("Quitter", false);
        retry.setPreferredSize(new Dimension(170, 36));
        quit.setPreferredSize(new Dimension(110, 36));
        btnRow.add(retry);
        btnRow.add(javax.swing.Box.createHorizontalStrut(10));
        btnRow.add(quit);
        form.add(btnRow, gbc);

        getContentPane().add(form, BorderLayout.CENTER);

        retry.addActionListener(e -> doConfirm());
        quit.addActionListener(e -> doQuit());
        hostField.addActionListener(e -> doConfirm());
        portField.addActionListener(e -> doConfirm());
        getRootPane().setDefaultButton(retry);

        setMinimumSize(new Dimension(500, 380));
        pack();
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        setLocation((screen.width - getWidth()) / 2, (screen.height - getHeight()) / 2);
        hostField.selectAll();
        hostField.requestFocus();
    }

    public final void setReason(String reason) {
        errorLabel.setForeground(Theme.DANGER);
        errorLabel.setText("<html><i>" + reason + "</i><br>"
                + "Verifiez que le serveur central est demarre et que le port est correct.</html>");
    }

    private void doConfirm() {
        confirmed = true;
        decided = true;
        setVisible(false);
        dispose();
    }

    private void doQuit() {
        confirmed = false;
        decided = true;
        setVisible(false);
        dispose();
    }

    /** Bloque jusqu'a la decision de l'utilisateur (pompage partage: voir ModalEventPump). */
    public void showAndWait() {
        setVisible(true);
        ModalEventPump.pump(() -> decided);
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public String getHost() {
        String h = hostField.getText().trim();
        return h.isEmpty() ? "localhost" : h;
    }

    public int getPort() {
        try {
            return Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            return 1099;
        }
    }
}
