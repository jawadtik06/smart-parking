package com.parking.client.view.ui;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicLabelUI;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** Etiquettes (et cellules de tableau) dessinees avec les metriques de {@link Text}. */
public final class SignLabelUI extends BasicLabelUI {

    private static final SignLabelUI SHARED = new SignLabelUI();

    public static ComponentUI createUI(JComponent c) {
        return SHARED;
    }

    @Override
    protected String layoutCL(JLabel label, FontMetrics fm, String text, Icon icon,
                              Rectangle view, Rectangle iconR, Rectangle textR) {
        return super.layoutCL(label, Text.metrics(Text.covering(label.getFont(), text)),
                text, icon, view, iconR, textR);
    }

    @Override
    protected void paintEnabledText(JLabel label, Graphics g, String s, int x, int y) {
        Font font = label.getFont();
        Graphics2D g2 = Text.prepare(g);
        g2.setColor(label.getForeground());
        Text.draw(g2, font, s, x, y + opticalShift(font));
        g2.dispose();
    }

    @Override
    protected void paintDisabledText(JLabel label, Graphics g, String s, int x, int y) {
        Graphics2D g2 = Text.prepare(g);
        g2.setColor(Theme.OUTLINE);
        Text.draw(g2, label.getFont(), s, x, y + opticalShift(label.getFont()));
        g2.dispose();
    }

    /** Overpass est haute dans son cadre: on recentre sur la hauteur des capitales. */
    private static int opticalShift(Font font) {
        FontMetrics fm = Text.metrics(font);
        float centered = (fm.getAscent() + fm.getDescent() + Text.capHeight(font)) / 2f;
        float room = fm.getDescent() - font.getSize2D() * 0.26f;
        return Math.max(0, Math.round(Math.min(centered - fm.getAscent(), room)));
    }
}
