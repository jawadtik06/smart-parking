package com.parking.client.view.ui;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.util.function.Function;

/** Liste deroulante alignee sur les champs de saisie. */
public final class SignComboBoxUI extends BasicComboBoxUI {

    public static ComponentUI createUI(JComponent c) {
        return new SignComboBoxUI();
    }

    /** Rendu standard d'un element a partir de son libelle. */
    @SuppressWarnings("unchecked")
    public static <T> ListCellRenderer<T> renderer(Function<T, String> label) {
        DefaultListCellRenderer base = new DefaultListCellRenderer();
        return (list, value, index, selected, focus) -> {
            JLabel l = (JLabel) base.getListCellRendererComponent(
                    (JList<Object>) (JList<?>) list, "", index, selected, false);
            l.setText(value == null ? " " : label.apply(value));
            l.setBorder(index < 0 ? BorderFactory.createEmptyBorder() : Theme.pad(8, 12, 8, 12));
            l.setOpaque(index >= 0);
            return l;
        };
    }

    @Override
    protected void installDefaults() {
        super.installDefaults();
        comboBox.setBorder(new FieldBorder(new Insets(1, 12, 1, 6)));
        comboBox.setMaximumRowCount(10);
    }

    @Override
    protected void installListeners() {
        super.installListeners();
        comboBox.addFocusListener(FieldBorder.REPAINT);
    }

    @Override
    protected void uninstallListeners() {
        comboBox.removeFocusListener(FieldBorder.REPAINT);
        super.uninstallListeners();
    }

    @Override
    protected ListCellRenderer<Object> createRenderer() {
        return renderer(String::valueOf);
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return new Dimension(super.getPreferredSize(c).width + 24, Theme.CONTROL_HEIGHT);
    }

    @Override
    public Dimension getMinimumSize(JComponent c) {
        return new Dimension(100, Theme.CONTROL_HEIGHT);
    }

    @Override
    protected JButton createArrowButton() {
        JButton arrow = new JButton() {
            @Override
            public void paint(Graphics g) {
                Graphics2D g2 = Text.prepare(g);
                g2.setColor(comboBox.isEnabled() ? Theme.INK : Theme.OUTLINE);
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                float x = getWidth() / 2f;
                float y = getHeight() / 2f;
                Path2D.Float p = new Path2D.Float();
                p.moveTo(x - 4.5f, y - 2.2f);
                p.lineTo(x, y + 2.3f);
                p.lineTo(x + 4.5f, y - 2.2f);
                g2.draw(p);
                g2.dispose();
            }
        };
        arrow.setFocusable(false);
        arrow.setName("ComboBox.arrowButton");
        return arrow;
    }

    @Override
    public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
        // Le fond du composant suffit; le focus est indique par le contour.
    }

    @Override
    public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
        Component c = comboBox.getRenderer().getListCellRendererComponent(
                listBox, comboBox.getSelectedItem(), -1, false, false);
        c.setForeground(comboBox.isEnabled() ? Theme.INK : Theme.INK_SOFT);
        c.setFont(comboBox.getFont());
        currentValuePane.paintComponent(g, c, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, true);
    }

    @Override
    protected ComboPopup createPopup() {
        BasicComboPopup popup = new BasicComboPopup(comboBox);
        popup.setBorder(BorderFactory.createLineBorder(Theme.OUTLINE));
        return popup;
    }
}
