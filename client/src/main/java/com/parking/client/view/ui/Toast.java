package com.parking.client.view.ui;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Compte rendu d'une operation, en bas de la fenetre. Le message disparait
 * seul; un echec reste affiche plus longtemps qu'un succes.
 */
public final class Toast extends JPanel {

    private static final int SUCCESS_MS = 5000;
    private static final int FAILURE_MS = 12000;
    private static final int MAX_TEXT = 620;

    private final transient JRootPane root;
    private final JLabel label = Theme.label("", Theme.semibold(14), Color.WHITE);
    private final Timer hide = new Timer(SUCCESS_MS, e -> setVisible(false));

    public Toast(JRootPane root) {
        super(new BorderLayout(14, 0));
        this.root = root;
        setOpaque(false);
        setVisible(false);
        setBorder(Theme.pad(6, 16, 6, 8));
        label.setIconTextGap(12);
        add(label, BorderLayout.CENTER);
        JButton close = new JButton() {
            @Override
            public void paint(Graphics g) {
                Graphics2D g2 = Text.prepare(g);
                g2.setColor(new Color(255, 255, 255,
                        getModel().isRollover() || Theme.focusVisible(this) ? 255 : 170));
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                float x = getWidth() / 2f;
                float y = getHeight() / 2f;
                g2.draw(new Line2D.Float(x - 5, y - 5, x + 5, y + 5));
                g2.draw(new Line2D.Float(x - 5, y + 5, x + 5, y - 5));
                g2.dispose();
            }
        };
        Theme.style(close, Theme.Kind.QUIET);
        close.getAccessibleContext().setAccessibleName("Fermer le message");
        close.addActionListener(e -> setVisible(false));
        add(close, BorderLayout.EAST);
        hide.setRepeats(false);

        root.getLayeredPane().add(this, JLayeredPane.POPUP_LAYER);
        root.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                place();
            }
        });
    }

    public void show(boolean success, String message) {
        label.setIcon((success ? RoadSign.DONE : RoadSign.NO_ENTRY).icon(22));
        label.setText(Text.clip(label.getFont(), message, MAX_TEXT));
        label.setToolTipText(label.getText().equals(message) ? null : message);
        place();
        setVisible(true);
        hide.setInitialDelay(success ? SUCCESS_MS : FAILURE_MS);
        hide.restart();
    }

    private void place() {
        Dimension size = getPreferredSize();
        setBounds((root.getWidth() - size.width) / 2, root.getHeight() - size.height - 28,
                size.width, size.height);
        validate();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Text.prepare(g);
        g2.setColor(Theme.INK);
        g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 14, 14));
        g2.dispose();
    }
}
