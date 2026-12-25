package com.parking.client.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Charte graphique partagee par toutes les vues: palette, typographie,
 * composants styles (boutons, tableaux, cartes KPI) et helpers de mise en page.
 */
public final class Theme {

    // ----- Palette -----
    public static final Color BG          = new Color(0xF2F4F7);
    public static final Color SURFACE     = Color.WHITE;
    public static final Color PRIMARY     = new Color(0x0F4C81);
    public static final Color PRIMARY_DARK = new Color(0x0B3A63);
    public static final Color PRIMARY_SOFT = new Color(0xE3EDF6);
    public static final Color ACCENT      = new Color(0x1B7F4B);
    public static final Color WARNING     = new Color(0xB26A00);
    public static final Color DANGER      = new Color(0xC62828);
    public static final Color TEXT        = new Color(0x1C242C);
    public static final Color MUTED       = new Color(0x5B6770);
    public static final Color LINE        = new Color(0xD9DEE4);

    private Theme() {
    }

    /** Applique le look-and-feel systeme et la typographie commune. */
    public static void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // apparence par defaut acceptable
        }
        Font base = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        String[] keys = {
            "Label.font", "Button.font", "TextField.font", "PasswordField.font",
            "ComboBox.font", "Table.font", "TableHeader.font", "TabbedPane.font",
            "CheckBox.font", "OptionPane.messageFont", "OptionPane.buttonFont",
            "Menu.font", "MenuItem.font", "List.font", "ToolTip.font"
        };
        for (String key : keys) {
            UIManager.put(key, base);
        }
        UIManager.put("Table.rowHeight", 26);
        UIManager.put("Table.selectionBackground", PRIMARY_SOFT);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.gridColor", new Color(0xEBEEF2));
        UIManager.put("Panel.background", BG);
    }

    /** Panneau blanc avec bordure fine (carte). */
    public static JPanel card(int top, int left, int bottom, int right) {
        JPanel p = new JPanel();
        p.setBackground(SURFACE);
        p.setOpaque(true);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(LINE),
                BorderFactory.createEmptyBorder(top, left, bottom, right)));
        return p;
    }

    /** Bouton principal (plein, bleu) ou secondaire (contour). */
    public static JButton button(String text, boolean primary) {
        JButton b = new JButton(text);
        b.setFocusPainted(false);
        if (primary) {
            b.setBackground(PRIMARY);
            b.setForeground(Color.WHITE);
            b.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        } else {
            b.setBackground(SURFACE);
            b.setForeground(PRIMARY);
            b.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(PRIMARY),
                    BorderFactory.createEmptyBorder(7, 15, 7, 15)));
        }
        return b;
    }

    /** Applique la presentation standard aux tableaux. */
    public static void styleTable(JTable table) {
        table.setRowHeight(28);
        table.setAutoCreateRowSorter(true);
        table.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(PRIMARY_SOFT);
        table.setSelectionForeground(TEXT);
        JTableHeader header = table.getTableHeader();
        header.setPreferredSize(new Dimension(0, 34));
        header.setBackground(new Color(0xEAEFF4));
        header.setForeground(PRIMARY_DARK);
        header.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        header.setReorderingAllowed(false);
        table.setDefaultRenderer(Object.class, new StripeRenderer());
    }

    /** Cellule avec bandes alternees et alignement optionnel. */
    public static class StripeRenderer extends DefaultTableCellRenderer {
        private final int alignment;

        public StripeRenderer() {
            this(SwingConstants.LEFT);
        }

        public StripeRenderer(int alignment) {
            this.alignment = alignment;
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean sel,
                                                       boolean focus, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
            setHorizontalAlignment(alignment);
            if (!sel) {
                c.setBackground(row % 2 == 0 ? SURFACE : new Color(0xF7F9FB));
            }
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return c;
        }
    }

    /** Cellule de taux d'occupation coloree (vert / orange / rouge). */
    public static final class RateRenderer extends DefaultTableCellRenderer {
        public RateRenderer() {
            setHorizontalAlignment(SwingConstants.RIGHT);
        }

        @Override
        protected void setValue(Object value) {
            setText(String.valueOf(value));
            String s = String.valueOf(value).replace("%", "").trim();
            try {
                double rate = Double.parseDouble(s);
                setForeground(rate >= 80 ? DANGER : rate >= 50 ? WARNING : ACCENT);
            } catch (NumberFormatException e) {
                setForeground(TEXT);
            }
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean sel,
                                                       boolean focus, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, sel, focus, row, col);
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return c;
        }
    }

    /** Petite carte indicateur (KPI) avec valeur et legende. */
    public static final class KpiCard extends JPanel {
        private static final int ARC = 14;
        private final JLabel valueLabel = new JLabel("-");
        private final Color accent;

        public KpiCard(String caption, Color accent) {
            this.accent = accent;
            setOpaque(false);
            setPreferredSize(new Dimension(150, 74));
            setLayout(new java.awt.BorderLayout());
            valueLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
            valueLabel.setForeground(accent);
            valueLabel.setHorizontalAlignment(SwingConstants.CENTER);
            valueLabel.setBorder(BorderFactory.createEmptyBorder(8, 4, 0, 4));
            JLabel cap = new JLabel(caption);
            cap.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            cap.setForeground(MUTED);
            cap.setHorizontalAlignment(SwingConstants.CENTER);
            cap.setBorder(BorderFactory.createEmptyBorder(0, 4, 6, 4));
            add(valueLabel, java.awt.BorderLayout.CENTER);
            add(cap, java.awt.BorderLayout.SOUTH);
        }

        public void setValue(String value) {
            valueLabel.setText(value);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(SURFACE);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
            g2.setColor(LINE);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
            g2.setColor(accent);
            g2.fillRoundRect(2, getHeight() - 5, getWidth() - 5, 3, 2, 2);
            g2.dispose();
        }
    }

    /** Libelle en gras coloré (titres de sections). */
    public static JLabel strongLabel(String text, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        l.setForeground(color == null ? TEXT : color);
        return l;
    }

    /** Libelle avec pastille coloree (barre d'etat). */
    public static JLabel statusDotLabel(String text, Color color) {
        JLabel l = new JLabel("\u25CF  " + text);
        l.setForeground(color);
        l.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        return l;
    }
}
