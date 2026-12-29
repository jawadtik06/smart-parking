package com.parking.client.view;

import com.parking.client.view.ui.Paragraph;
import com.parking.client.view.ui.Stack;
import com.parking.client.view.ui.Text;
import com.parking.client.view.ui.Theme;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * Base des deux fenetres affichees avant la session: panneau P a gauche,
 * formulaire a droite.
 *
 * Ce sont des JFrame et non des JDialog: les dialogues modaux n'obtiennent pas
 * le focus clavier sous XWayland/WSLg. {@link #showAndWait()} assure le blocage
 * jusqu'a la decision de l'utilisateur (voir ModalEventPump).
 */
abstract class GateWindow extends JFrame {

    private static final int FORM_WIDTH = 340;

    private final Stack form = new Stack();
    private final Paragraph message = new Paragraph("", FORM_WIDTH);
    private volatile boolean accepted;
    private volatile boolean decided;

    /** @param lit faux pour un panneau eteint (serveur injoignable) */
    GateWindow(String windowTitle, boolean lit, String heading) {
        super(windowTitle);
        setIconImages(Theme.windowIcons());
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                decide(false);
            }
        });
        JPanel right = new JPanel(new GridBagLayout());
        // Ancre en haut: l'apparition d'un message ne deplace pas les champs.
        GridBagConstraints c = new GridBagConstraints();
        c.weighty = 1;
        c.anchor = GridBagConstraints.NORTH;
        c.insets = new Insets(92, 0, 0, 0);
        right.add(form, c);
        form.append(Theme.label(heading, Theme.bold(24), Theme.INK), 0);
        add(new Sign(lit), BorderLayout.WEST);
        add(right, BorderLayout.CENTER);
    }

    /** Ajoute un champ precede de son etiquette. */
    final void addField(String label, JComponent field, int gapBefore) {
        form.append(Theme.fieldLabel(label, field), gapBefore);
        form.append(field, 5);
    }

    final void addRow(Component row, int gapBefore) {
        form.append(row, gapBefore);
    }

    final void addMessage(int gapBefore) {
        form.append(message, gapBefore);
    }

    /** Ajoute les boutons, puis dimensionne et centre la fenetre. */
    final void finish(JButton confirm, JButton quit, JComponent firstField) {
        JPanel buttons = new JPanel(new BorderLayout(10, 0));
        buttons.add(confirm, BorderLayout.CENTER);
        buttons.add(quit, BorderLayout.EAST);
        form.append(buttons, 22);
        quit.addActionListener(e -> decide(false));
        getRootPane().setDefaultButton(confirm);
        setSize(800, 500);
        setMinimumSize(new Dimension(720, 460));
        setLocationRelativeTo(null);
        firstField.requestFocus();
    }

    final void setMessage(String text, Color color) {
        message.setText(text);
        message.setForeground(color);
        form.revalidate();
    }

    final void decide(boolean accept) {
        accepted = accept;
        decided = true;
        setVisible(false);
        dispose();
    }

    final boolean accepted() {
        return accepted;
    }

    /** Bloque jusqu'a la decision de l'utilisateur. A appeler sur l'EDT. */
    public final void showAndWait() {
        setVisible(true);
        ModalEventPump.pump(() -> decided);
    }

    /** Le panneau de parking, bleu lorsque le serveur repond, gris sinon. */
    private static final class Sign extends JLabel {

        private final boolean lit;

        Sign(boolean lit) {
            this.lit = lit;
            setPreferredSize(new Dimension(300, 0));
            getAccessibleContext().setAccessibleName("Gestion intelligente de parkings");
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = Text.prepare(graphics);
            int w = getWidth();
            int h = getHeight();
            g.setColor(lit ? Theme.SIGN : Theme.SIGN_OFF);
            g.fillRect(0, 0, w, h);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(3f));
            g.draw(new RoundRectangle2D.Float(12, 12, w - 24, h - 24, 24, 24));
            Font p = Theme.bold(250);
            Text.draw(g, p, "P", 38, 238);
            Font name = Theme.bold(22);
            Text.draw(g, name, "Gestion intelligente", 40, h - 74);
            Text.draw(g, name, "de parkings", 40, h - 46);
            g.dispose();
        }
    }
}
