package com.parking.client.view.ui;

import javax.swing.JComponent;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicPasswordFieldUI;
import java.awt.Dimension;

/** Meme presentation que {@link SignTextFieldUI} pour les mots de passe. */
public final class SignPasswordFieldUI extends BasicPasswordFieldUI {

    public static ComponentUI createUI(JComponent c) {
        return new SignPasswordFieldUI();
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        getComponent().setBorder(new FieldBorder(SignTextFieldUI.INSETS));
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
}
