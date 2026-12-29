package com.parking.client.view.ui;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicTextFieldUI;
import javax.swing.text.JTextComponent;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;

/** Champ de saisie avec contour arrondi et texte indicatif. */
public final class SignTextFieldUI extends BasicTextFieldUI {

    /** Propriete client (String): texte indicatif affiche tant que le champ est vide. */
    public static final String PLACEHOLDER = "sign.placeholder";

    static final Insets INSETS = new Insets(9, 12, 5, 12);

    public static ComponentUI createUI(JComponent c) {
        return new SignTextFieldUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        getComponent().setBorder(new FieldBorder(INSETS));
    }

    @Override
    protected void installListeners() {
        super.installListeners();
        getComponent().addFocusListener(FieldBorder.REPAINT);
    }

    @Override
    protected void uninstallListeners() {
        getComponent().removeFocusListener(FieldBorder.REPAINT);
        super.uninstallListeners();
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return new Dimension(super.getPreferredSize(c).width, Theme.CONTROL_HEIGHT);
    }

    @Override
    public Dimension getMinimumSize(JComponent c) {
        return new Dimension(60, Theme.CONTROL_HEIGHT);
    }

    @Override
    protected void paintSafely(Graphics g) {
        super.paintSafely(g);
        JTextComponent field = getComponent();
        if (field.getDocument().getLength() == 0
                && field.getClientProperty(PLACEHOLDER) instanceof String hint) {
            Graphics2D g2 = Text.prepare(g);
            g2.setColor(Theme.INK_SOFT);
            Text.draw(g2, field.getFont(), hint, INSETS.left,
                    Text.centeredBaseline(field.getFont(), 0, field.getHeight()));
            g2.dispose();
        }
    }
}
