package com.parking.client.view.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

/** Pictogrammes de l'interface, repris de panneaux routiers connus de tous. */
public enum RoadSign {

    /** Panneau P. */
    PARKING {
        @Override
        void paint(Graphics2D g, float s) {
            g.setColor(Theme.SIGN);
            g.fill(new RoundRectangle2D.Float(0, 0, s, s, s * 0.28f, s * 0.28f));
            g.setColor(Color.WHITE);
            Font f = Theme.bold(s * 0.86f);
            Text.draw(g, f, "P", (s - Text.width(f, "P")) / 2f + s * 0.02f,
                    (s + Text.capHeight(f)) / 2f);
        }
    },

    /** Triangle d'avertissement: seuil d'occupation ou anomalie de capteur. */
    WARNING {
        @Override
        void paint(Graphics2D g, float s) {
            float m = s * 0.1f;
            Path2D.Float t = new Path2D.Float();
            t.moveTo(s / 2f, m);
            t.lineTo(s - m, s - m * 1.6f);
            t.lineTo(m, s - m * 1.6f);
            t.closePath();
            g.setColor(Theme.RESERVED);
            g.fill(t);
            g.setStroke(new BasicStroke(s * 0.11f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(t);
            g.setColor(Theme.INK);
            g.fill(new Rectangle2D.Float(s * 0.455f, s * 0.36f, s * 0.09f, s * 0.24f));
            g.fill(new Ellipse2D.Float(s * 0.445f, s * 0.665f, s * 0.11f, s * 0.11f));
        }
    },

    /** Sens interdit: parking complet, operation refusee. */
    NO_ENTRY {
        @Override
        void paint(Graphics2D g, float s) {
            g.setColor(Theme.FULL);
            g.fill(new Ellipse2D.Float(s * 0.04f, s * 0.04f, s * 0.92f, s * 0.92f));
            g.setColor(Color.WHITE);
            g.fill(new Rectangle2D.Float(s * 0.21f, s * 0.41f, s * 0.58f, s * 0.18f));
        }
    },

    /** Panneau P eteint et barre: agent hors ligne. */
    OFFLINE {
        @Override
        void paint(Graphics2D g, float s) {
            RoundRectangle2D.Float box = new RoundRectangle2D.Float(0, 0, s, s, s * 0.28f, s * 0.28f);
            g.setColor(Theme.SIGN_OFF);
            g.fill(box);
            g.setColor(Color.WHITE);
            Font f = Theme.bold(s * 0.8f);
            Text.draw(g, f, "P", (s - Text.width(f, "P")) / 2f + s * 0.02f,
                    (s + Text.capHeight(f)) / 2f);
            g.setColor(Theme.SIGN_OFF);
            g.setStroke(new BasicStroke(s * 0.24f));
            g.draw(new java.awt.geom.Line2D.Float(s * 0.2f, s * 0.8f, s * 0.8f, s * 0.2f));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(s * 0.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new java.awt.geom.Line2D.Float(s * 0.18f, s * 0.82f, s * 0.82f, s * 0.18f));
        }
    },

    /** Coche: operation reussie. */
    DONE {
        @Override
        void paint(Graphics2D g, float s) {
            g.setColor(Theme.FREE);
            g.fill(new Ellipse2D.Float(s * 0.04f, s * 0.04f, s * 0.92f, s * 0.92f));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(s * 0.12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D.Float check = new Path2D.Float();
            check.moveTo(s * 0.29f, s * 0.52f);
            check.lineTo(s * 0.44f, s * 0.67f);
            check.lineTo(s * 0.72f, s * 0.35f);
            g.draw(check);
        }
    };

    abstract void paint(Graphics2D g, float size);

    public Icon icon(int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = Text.prepare(g);
                g2.translate(x, y);
                paint(g2, size);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    Image image(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics g = image.getGraphics();
        icon(size).paintIcon(null, g, 0, 0);
        g.dispose();
        return image;
    }
}
