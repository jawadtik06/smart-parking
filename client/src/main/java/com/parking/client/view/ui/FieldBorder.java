package com.parking.client.view.ui;

import javax.swing.border.AbstractBorder;
import javax.swing.plaf.UIResource;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.geom.RoundRectangle2D;

/** Contour des champs de saisie et des listes deroulantes; bleu et plus epais avec le focus. */
final class FieldBorder extends AbstractBorder implements UIResource {

    /** Redessine le contour lorsque le focus change. */
    static final FocusListener REPAINT = new FocusListener() {
        @Override
        public void focusGained(FocusEvent e) {
            e.getComponent().repaint();
        }

        @Override
        public void focusLost(FocusEvent e) {
            e.getComponent().repaint();
        }
    };

    private final Insets insets;

    FieldBorder(Insets insets) {
        this.insets = insets;
    }

    @Override
    public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
        Graphics2D g2 = Text.prepare(g);
        boolean focus = c.isFocusOwner();
        float line = focus ? 2f : 1f;
        g2.setColor(focus ? Theme.SIGN : c.isEnabled() ? Theme.OUTLINE : Theme.RULE);
        g2.setStroke(new BasicStroke(line));
        g2.draw(new RoundRectangle2D.Float(x + line / 2, y + line / 2, w - line, h - line,
                Theme.CONTROL_ARC, Theme.CONTROL_ARC));
        g2.dispose();
    }

    @Override
    public Insets getBorderInsets(Component c, Insets out) {
        out.set(insets.top, insets.left, insets.bottom, insets.right);
        return out;
    }
}
