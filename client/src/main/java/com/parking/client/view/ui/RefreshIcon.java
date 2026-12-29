package com.parking.client.view.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;

/** Fleche circulaire du bouton Actualiser. */
public final class RefreshIcon implements Icon {

    private static final int SIZE = 18;

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = Text.prepare(g);
        g2.translate(x, y);
        g2.setColor(Theme.INK_SOFT);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Arc2D.Float(3, 3, 12, 12, 30, 290, Arc2D.OPEN));
        Path2D.Float head = new Path2D.Float();
        head.moveTo(10.4f, 6.4f);
        head.lineTo(14.6f, 6.4f);
        head.lineTo(14.6f, 2.2f);
        g2.draw(head);
        g2.dispose();
    }

    @Override
    public int getIconWidth() {
        return SIZE;
    }

    @Override
    public int getIconHeight() {
        return SIZE;
    }
}
