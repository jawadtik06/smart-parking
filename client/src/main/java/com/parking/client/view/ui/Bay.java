package com.parking.client.view.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;

/**
 * La place de parking, vue de dessus: deux lignes peintes fermees par une
 * bordure, ouvertes cote voie. Le meme dessin sert de jauge sur le panneau
 * (une case par place) et de pictogramme de statut partout ailleurs.
 */
public enum Bay {

    FREE, RESERVED, OCCUPIED, CANCELLED;

    /** En dessous de cette largeur, les separations deviendraient une trame illisible. */
    private static final int MIN_BAY = 4;
    private static final int MAX_BAY = 11;

    /** Pictogramme d'une place dans cet etat. */
    public Icon icon() {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = Text.prepare(g);
                int w = getIconWidth();
                int h = getIconHeight();
                if (Bay.this == RESERVED || Bay.this == OCCUPIED) {
                    g2.setColor(Bay.this == RESERVED ? Theme.RESERVED : Theme.SIGN);
                    g2.fillRect(x + 3, y + 3, w - 6, h - 3);
                }
                g2.setColor(Bay.this == CANCELLED ? Theme.OUTLINE : Theme.INK_SOFT);
                g2.fillRect(x, y, w, 1);
                g2.fillRect(x, y, 1, h);
                g2.fillRect(x + w - 1, y, 1, h);
                if (Bay.this == CANCELLED) {
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.draw(new Line2D.Float(x + 3, y + h - 1, x + w - 3, y + 4));
                }
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return 13;
            }

            @Override
            public int getIconHeight() {
                return 18;
            }
        };
    }

    /**
     * Largeur d'une place pour que le plus grand parking tienne dans l'espace
     * disponible. La meme valeur sert a tous: les longueurs restent comparables.
     */
    public static float unit(int largestTotal, int width) {
        if (largestTotal <= 0) {
            return MAX_BAY;
        }
        float exact = (width - 1f) / largestTotal;
        return exact < MIN_BAY ? exact : Math.min(MAX_BAY, (float) Math.floor(exact));
    }

    /**
     * Dessine une case par place: occupees, puis reservees, puis libres. C'est
     * un comptage, pas un plan: le serveur ne transmet pas la position des places.
     */
    public static void paintStrip(Graphics2D g, int x, int y, int height, float unit,
                                  int occupied, int reserved, int total,
                                  Color line, Color occupiedColor, Color reservedColor) {
        int end = Math.round(total * unit);
        if (unit < MIN_BAY) {
            // Tres grand parking: jauge continue a la meme echelle.
            int a = Math.round(occupied * unit);
            int b = Math.round((occupied + reserved) * unit);
            g.setColor(occupiedColor);
            g.fillRect(x, y + 2, a, height - 2);
            g.setColor(reservedColor);
            g.fillRect(x + a, y + 2, b - a, height - 2);
            g.setColor(line);
            g.fillRect(x, y, end + 1, 1);
            g.fillRect(x, y, 1, height);
            g.fillRect(x + end, y, 1, height);
            return;
        }
        int u = (int) unit;
        int taken = Math.min(total, occupied + reserved);
        for (int i = 0; i < taken; i++) {
            g.setColor(i < occupied ? occupiedColor : reservedColor);
            g.fillRect(x + i * u + 1, y, u - 1, height);
        }
        if (taken < total) {
            // Marquage au sol des places libres; les blocs pleins n'en ont pas besoin.
            g.setColor(line);
            g.fillRect(x + taken * u, y, end - taken * u + 1, 1);
            for (int i = taken; i <= total; i++) {
                g.fillRect(x + i * u, y, 1, height);
            }
        }
    }
}
