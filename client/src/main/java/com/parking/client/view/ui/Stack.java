package com.parking.client.view.ui;

import javax.swing.JPanel;
import javax.swing.Scrollable;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.util.HashMap;
import java.util.Map;

/**
 * Colonne: chaque composant occupe toute la largeur et sa hauteur preferee,
 * precede de l'espace indique a l'ajout. Les composants masques, et leur
 * espace, disparaissent.
 */
public final class Stack extends JPanel implements Scrollable {

    private final transient Map<Component, Integer> gaps = new HashMap<>();

    public Stack() {
        setOpaque(false);
        setLayout(new Column());
    }

    /** Ajoute un composant en bas de la colonne. */
    public void append(Component child, int gapBefore) {
        gaps.put(child, gapBefore);
        add(child);
    }

    @Override
    public void removeAll() {
        super.removeAll();
        gaps.clear();
    }

    // Dans un defilement, la colonne suit la largeur visible et ne defile qu'en hauteur.

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 20;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return visible.height;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    private final class Column implements LayoutManager {
        @Override
        public void layoutContainer(Container parent) {
            Insets in = parent.getInsets();
            int y = in.top;
            for (Component c : parent.getComponents()) {
                if (c.isVisible()) {
                    y += gaps.getOrDefault(c, 0);
                    int h = c.getPreferredSize().height;
                    c.setBounds(in.left, y, parent.getWidth() - in.left - in.right, h);
                    y += h;
                }
            }
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            int w = 0;
            int h = 0;
            for (Component c : parent.getComponents()) {
                if (c.isVisible()) {
                    Dimension d = c.getPreferredSize();
                    w = Math.max(w, d.width);
                    h += gaps.getOrDefault(c, 0) + d.height;
                }
            }
            return new Dimension(w + in.left + in.right, h + in.top + in.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return preferredLayoutSize(parent);
        }

        @Override
        public void addLayoutComponent(String name, Component c) {
            // l'espace est fourni par Stack.append
        }

        @Override
        public void removeLayoutComponent(Component c) {
            gaps.remove(c);
        }
    }
}
