package com.parking.client.view.ui;

import javax.swing.JLabel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;

/** Texte sur plusieurs lignes, coupe aux espaces selon une largeur fixe. */
public final class Paragraph extends JLabel {

    private static final float LEADING = 1.45f;

    private final int width;

    public Paragraph(String text, int width) {
        this(text, width, Theme.text(14), Theme.INK_SOFT);
    }

    public Paragraph(String text, int width, Font font, Color color) {
        super(text);
        this.width = width;
        setFont(font);
        setForeground(color);
    }

    private List<String> lines() {
        List<String> lines = new ArrayList<>();
        String text = getText() == null ? "" : getText();
        for (String block : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : block.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && Text.width(getFont(), candidate) > width) {
                    lines.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(candidate);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    private float lineHeight() {
        return Math.round(getFont().getSize2D() * LEADING);
    }

    @Override
    public Dimension getPreferredSize() {
        // Appele par le constructeur de JLabel avant l'initialisation de la largeur.
        if (width == 0 || getFont() == null) {
            return super.getPreferredSize();
        }
        java.awt.Insets in = getInsets();
        boolean empty = getText() == null || getText().isBlank();
        return new Dimension(width + in.left + in.right,
                (empty ? 0 : Math.round(lines().size() * lineHeight())) + in.top + in.bottom);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Text.prepare(g);
        g2.setColor(getForeground());
        float y = getInsets().top;
        for (String line : lines()) {
            Text.draw(g2, getFont(), line, getInsets().left,
                    Text.centeredBaseline(getFont(), y, lineHeight()));
            y += lineHeight();
        }
        g2.dispose();
    }
}
