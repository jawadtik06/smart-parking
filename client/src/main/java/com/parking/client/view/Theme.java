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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Charte graphique partagee par toutes les vues: palette, typographie,
 * composants styles (boutons, tableaux, cartes KPI) et helpers de mise en page.
 *
 * Les boutons sont entierement peints a la main pour ignorer le Look & Feel
 * systeme: le LAF natif Windows/macOS ecrase setBackground/setForeground sur
 * JButton, ce qui rendait les boutons incolores selon la plateforme.
 */
public final class Theme {

    // ----- Palette -----
    public static final Color BG           = new Color(0xF2F4F7);
    public static final Color SURFACE      = Color.WHITE;
    public static final Color PRIMARY      = new Color(0x0F4C81);
    public static final Color PRIMARY_DARK = new Color(0x0B3A63);
    public static final Color PRIMARY_SOFT = new Color(0xE3EDF6);
    public static final Color ACCENT       = new Color(0x1B7F4B);
    public static final Color WARNING      = new Color(0xB26A00);
    public static final Color DANGER       = new Color(0xC62828);
    public static final Color TEXT         = new Color(0x1C242C);
    public static final Color MUTED        = new Color(0x5B6770);
    public static final Color LINE         = new Color(0xD9DEE4);

    private static final int BTN_ARC = 6;

    private Theme() {
    }

    /**
     * Applique le Look & Feel Nimbus (meileure fidelite cross-platform) ou,
     * a defaut, Metal, puis la typographie commune.  Le LAF systeme (Windows,
     * macOS) est intentionnellement evite: il ecrase les couleurs de fond et
     * de texte des boutons independamment de setBackground/setForeground.
     */
    public static void install() {
        // Essayer Nimbus d'abord (integre au JDK depuis Java 6, bonne fidelite).
        boolean nimbus = false;
        for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
            if ("Nimbus".equals(info.getName())) {
                try {
                    UIManager.setLookAndFeel(info.getClassName());
                    nimbus = true;
                } catch (Exception ignored) { }
                break;
            }
        }
        // Fallback: Metal (toujours present, respecte setBackground sur JButton).
        if (!nimbus) {
            try {
                UIManager.setLookAndFeel(
                    "javax.swing.plaf.metal.MetalLookAndFeel");
            } catch (Exception ignored) { }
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
        // Neutraliser la bordure de focus de Nimbus sur les champs de texte.
        UIManager.put("TextField[Focused].borderPainter", null);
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

    /**
     * Bouton entierement peint a la main: fonctionne identiquement sur
     * Windows, Linux et macOS quel que soit le LAF charge.
     *
     * @param text    libelle du bouton
     * @param primary vrai = fond bleu plein; faux = contour bleu sur fond blanc
     */
    public static JButton button(String text, boolean primary) {
        JButton b = new FlatButton(text, primary);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    // ------------------------------------------------------------------
    // Bouton peint a la main
    // ------------------------------------------------------------------

    private static final class FlatButton extends JButton {

        private final boolean primary;
        private boolean hovered;
        private boolean pressed;

        FlatButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            setForeground(primary ? Color.WHITE : PRIMARY);
            setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));

            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true;  repaint(); }
                @Override public void mouseExited(MouseEvent e)  { hovered = false; repaint(); }
                @Override public void mousePressed(MouseEvent e) { pressed = true;  repaint(); }
                @Override public void mouseReleased(MouseEvent e){ pressed = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            if (primary) {
                // Fond degrade bleu, plus fonce si survole/presse.
                Color top = pressed ? PRIMARY_DARK
                           : hovered ? new Color(0x1259A0) : PRIMARY;
                Color bot = pressed ? new Color(0x082D52)
                           : hovered ? new Color(0x0D4476) : PRIMARY_DARK;
                g2.setPaint(new GradientPaint(0, 0, top, 0, h, bot));
                g2.fillRoundRect(0, 0, w - 1, h - 1, BTN_ARC, BTN_ARC);
                // Liseret superieur clair pour l'effet de relief.
                g2.setColor(new Color(255, 255, 255, 40));
                g2.drawLine(2, 1, w - 3, 1);
            } else {
                // Fond blanc avec contour bleu, teinte legere au survol.
                g2.setColor(pressed ? PRIMARY_SOFT
                           : hovered ? new Color(0xEBF3FC) : SURFACE);
                g2.fillRoundRect(0, 0, w - 1, h - 1, BTN_ARC, BTN_ARC);
                g2.setColor(pressed ? PRIMARY_DARK : PRIMARY);
                g2.drawRoundRect(0, 0, w - 1, h - 1, BTN_ARC, BTN_ARC);
            }

            g2.dispose();

            // Libelle via la chaine parente (gere le texte, l'icone, le disabled).
            super.paintComponent(g);
        }

        @Override
        protected void paintBorder(Graphics g) {
            // Desactivee: le contour est dessine dans paintComponent.
        }
    }

    // ------------------------------------------------------------------
    // Tableau
    // ------------------------------------------------------------------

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
                c.setForeground(TEXT);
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

    // ------------------------------------------------------------------
    // Carte KPI
    // ------------------------------------------------------------------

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

    // ------------------------------------------------------------------
    // Helpers etiquettes
    // ------------------------------------------------------------------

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
