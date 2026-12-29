package com.parking.client.view.ui;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;

/** Barre de defilement fine, sans fleches. */
public final class SignScrollBarUI extends BasicScrollBarUI {

    /** Propriete client (Boolean): barre posee sur le bleu du panneau. */
    public static final String ON_SIGN = "sign.onSign";

    public static ComponentUI createUI(JComponent c) {
        return new SignScrollBarUI();
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
        if (!Boolean.TRUE.equals(c.getClientProperty(ON_SIGN))) {
            g.setColor(Theme.PAPER);
            g.fillRect(r.x, r.y, r.width, r.height);
        }
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
        if (r.isEmpty()) {
            return;
        }
        boolean active = isDragging || isThumbRollover();
        Graphics2D g2 = Text.prepare(g);
        if (Boolean.TRUE.equals(c.getClientProperty(ON_SIGN))) {
            g2.setColor(new Color(255, 255, 255, active ? 230 : 140));
        } else {
            g2.setColor(active ? Theme.INK_SOFT : new Color(0xB4BDC7));
        }
        boolean vertical = scrollbar.getOrientation() == JScrollBar.VERTICAL;
        g2.fill(vertical
                ? new RoundRectangle2D.Float(r.x + 3, r.y + 2, r.width - 6, r.height - 4, 6, 6)
                : new RoundRectangle2D.Float(r.x + 2, r.y + 3, r.width - 4, r.height - 6, 6, 6));
        g2.dispose();
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return none();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return none();
    }

    private static JButton none() {
        JButton b = new JButton();
        Dimension zero = new Dimension(0, 0);
        b.setPreferredSize(zero);
        b.setMinimumSize(zero);
        b.setMaximumSize(zero);
        b.setFocusable(false);
        return b;
    }
}
