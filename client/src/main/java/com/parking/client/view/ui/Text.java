package com.parking.client.view.ui;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * Dessin et mesure du texte avec avances fractionnaires.
 *
 * Par defaut Swing arrondit l'avance de chaque caractere au pixel, ce qui
 * desserre et resserre les lettres au hasard aux petites tailles. Tout le texte
 * de l'interface passe par cette classe pour garder l'espacement prevu par la
 * police. A n'utiliser que depuis l'EDT.
 */
public final class Text {

    private static final Graphics2D MEASURE =
            prepare(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics());
    private static final Map<Font, FontMetrics> METRICS = new HashMap<>();
    private static final Map<Font, Float> CAP_HEIGHTS = new HashMap<>();

    private Text() {
    }

    /** Copie du contexte graphique avec lissage; a liberer par l'appelant. */
    public static Graphics2D prepare(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g2;
    }

    /**
     * Police capable d'afficher le texte: Overpass ne couvre pas l'arabe, or un
     * nom de parking peut etre saisi en arabe dans la configuration d'un agent.
     */
    static Font covering(Font font, String s) {
        if (s == null || font.canDisplayUpTo(s) < 0) {
            return font;
        }
        int style = font.getFontName().contains("Regular") ? Font.PLAIN : Font.BOLD;
        return new Font(Font.SANS_SERIF, style, 1).deriveFont(font.getSize2D());
    }

    static FontMetrics metrics(Font font) {
        return METRICS.computeIfAbsent(font, MEASURE::getFontMetrics);
    }

    public static float width(Font font, String s) {
        return (float) metrics(covering(font, s)).getStringBounds(s, MEASURE).getWidth();
    }

    static float capHeight(Font font) {
        return CAP_HEIGHTS.computeIfAbsent(font, f -> (float) f.createGlyphVector(
                MEASURE.getFontRenderContext(), "H").getVisualBounds().getHeight());
    }

    /** Ligne de base qui centre optiquement les capitales dans la hauteur donnee. */
    public static float centeredBaseline(Font font, float top, float height) {
        return Math.round(top + (height + capHeight(font)) / 2f);
    }

    public static void draw(Graphics2D g, Font font, String s, float x, float baseline) {
        g.setFont(covering(font, s));
        g.drawString(s, x, baseline);
    }

    /** Coupe le texte avec des points de suspension s'il depasse la largeur. */
    public static String clip(Font font, String s, float max) {
        if (width(font, s) <= max) {
            return s;
        }
        int end = s.length();
        while (end > 0 && width(font, s.substring(0, end).stripTrailing() + "\u2026") > max) {
            end--;
        }
        return s.substring(0, end).stripTrailing() + "\u2026";
    }
}
