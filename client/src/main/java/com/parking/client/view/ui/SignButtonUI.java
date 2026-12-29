package com.parking.client.view.ui;

import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.LookAndFeel;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicButtonUI;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/** Boutons plats; l'apparence depend du role {@link Theme.Kind} porte par le bouton. */
public final class SignButtonUI extends BasicButtonUI {

    static final String KIND = "sign.kind";
    /** Propriete client (Integer): nombre affiche a cote du libelle, masque si nul. */
    public static final String BADGE = "sign.badge";

    private static final SignButtonUI SHARED = new SignButtonUI();
    private static final int GAP = 8;

    public static ComponentUI createUI(JComponent c) {
        return SHARED;
    }

    @Override
    protected void installDefaults(AbstractButton b) {
        super.installDefaults(b);
        LookAndFeel.installProperty(b, "opaque", Boolean.FALSE);
        // Le contour fait partie du dessin du bouton: pas de bordure Metal par-dessus.
        b.setBorder(null);
    }

    private static Theme.Kind kind(JComponent c) {
        return c.getClientProperty(KIND) instanceof Theme.Kind k ? k : Theme.Kind.SECONDARY;
    }

    private static int badge(JComponent c) {
        return c.getClientProperty(BADGE) instanceof Integer n ? n : 0;
    }

    private static Font font(Theme.Kind kind) {
        return Theme.semibold(kind == Theme.Kind.NAV ? 15 : 14);
    }

    private static String text(AbstractButton b) {
        return b.getText() == null ? "" : b.getText();
    }

    private static float contentWidth(AbstractButton b) {
        Theme.Kind kind = kind(b);
        float w = Text.width(font(kind), text(b));
        if (b.getIcon() != null) {
            w += b.getIcon().getIconWidth() + (text(b).isEmpty() ? 0 : GAP);
        }
        if (badge(b) > 0) {
            w += GAP + badgeWidth(badge(b));
        }
        return w;
    }

    private static float badgeWidth(int n) {
        return Math.max(20, Text.width(Theme.bold(12), String.valueOf(n)) + 12);
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        AbstractButton b = (AbstractButton) c;
        int side = switch (kind(b)) {
            case QUIET -> 10;
            case NAV -> 14;
            default -> 18;
        };
        if (text(b).isEmpty()) {
            return new Dimension(Theme.CONTROL_HEIGHT, Theme.CONTROL_HEIGHT);
        }
        return new Dimension((int) Math.ceil(contentWidth(b)) + 2 * side, Theme.CONTROL_HEIGHT);
    }

    @Override
    public Dimension getMinimumSize(JComponent c) {
        return getPreferredSize(c);
    }

    @Override
    public void paint(Graphics g, JComponent c) {
        AbstractButton b = (AbstractButton) c;
        Theme.Kind kind = kind(b);
        boolean enabled = b.isEnabled();
        boolean pressed = enabled && b.getModel().isArmed() && b.getModel().isPressed();
        boolean hover = enabled && b.getModel().isRollover();
        boolean on = b.isSelected();
        int w = b.getWidth();
        int h = b.getHeight();
        Graphics2D g2 = Text.prepare(g);

        Color fill = null;
        Color line = null;
        Color ink;
        switch (kind) {
            case PRIMARY -> {
                fill = !enabled ? Theme.RULE : pressed || hover ? Theme.SIGN_DEEP : Theme.SIGN;
                ink = enabled ? Color.WHITE : Theme.INK_SOFT;
            }
            case DANGER -> {
                fill = pressed || hover ? Theme.FULL_TINT : Theme.PAPER;
                line = enabled ? Theme.FULL : Theme.RULE;
                ink = enabled ? Theme.FULL : Theme.OUTLINE;
            }
            case QUIET -> {
                fill = pressed || hover ? Theme.SIGN_TINT : null;
                ink = enabled ? Theme.SIGN : Theme.OUTLINE;
            }
            case NAV -> ink = on ? Theme.SIGN : hover ? Theme.INK : Theme.INK_SOFT;
            default -> {
                fill = pressed || hover || on ? Theme.SIGN_TINT : Theme.PAPER;
                line = enabled ? Theme.OUTLINE : Theme.RULE;
                ink = enabled ? Theme.INK : Theme.OUTLINE;
            }
        }
        if (fill != null) {
            g2.setColor(fill);
            g2.fill(new RoundRectangle2D.Float(0, 0, w, h, Theme.CONTROL_ARC, Theme.CONTROL_ARC));
        }
        if (line != null) {
            g2.setColor(line);
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, Theme.CONTROL_ARC, Theme.CONTROL_ARC));
        }
        if (kind == Theme.Kind.NAV && on) {
            g2.setColor(Theme.SIGN);
            g2.fillRect(14, h - 3, w - 28, 3);
        }
        if (Theme.focusVisible(b)) {
            // Double trait: lisible sur le bleu comme sur le blanc.
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(kind == Theme.Kind.PRIMARY ? Color.WHITE : Theme.SIGN);
            g2.draw(new RoundRectangle2D.Float(3, 3, w - 6, h - 6, Theme.CONTROL_ARC - 4, Theme.CONTROL_ARC - 4));
        }

        Font font = font(kind);
        float x = (w - contentWidth(b)) / 2f;
        Icon icon = b.getIcon();
        if (icon != null) {
            icon.paintIcon(b, g2, Math.round(x), (h - icon.getIconHeight()) / 2);
            x += icon.getIconWidth() + GAP;
        }
        g2.setColor(ink);
        Text.draw(g2, font, text(b), x, Text.centeredBaseline(font, 0, h));
        int count = badge(b);
        if (count > 0) {
            x += Text.width(font, text(b)) + GAP;
            float bw = badgeWidth(count);
            Font small = Theme.bold(12);
            g2.setColor(Theme.FULL);
            g2.fill(new RoundRectangle2D.Float(x, (h - 20) / 2f, bw, 20, 8, 8));
            g2.setColor(Color.WHITE);
            Text.draw(g2, small, String.valueOf(count),
                    x + (bw - Text.width(small, String.valueOf(count))) / 2f,
                    Text.centeredBaseline(small, (h - 20) / 2f, 20));
        }
        g2.dispose();
    }
}
