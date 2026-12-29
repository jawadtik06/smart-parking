package com.parking.client.view.ui;

import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

/** Onglet de la barre de navigation; les fleches passent d'un onglet a l'autre. */
public final class NavButton extends JToggleButton {

    private static final int HEIGHT = 59;

    public NavButton(String text) {
        super(text);
        Theme.style(this, Theme.Kind.NAV);
        bind(KeyEvent.VK_LEFT, -1);
        bind(KeyEvent.VK_RIGHT, 1);
    }

    private void bind(int key, int step) {
        String name = "nav" + step;
        getInputMap().put(KeyStroke.getKeyStroke(key, 0), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Container bar = getParent();
                int next = bar.getComponentZOrder(NavButton.this) + step;
                if (next >= 0 && next < bar.getComponentCount()) {
                    Component c = bar.getComponent(next);
                    ((AbstractButton) c).doClick();
                    c.requestFocusInWindow();
                }
            }
        });
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(super.getPreferredSize().width, HEIGHT);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }
}
