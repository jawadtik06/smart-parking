package com.parking.client.view.ui;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.UIDefaults;
import javax.swing.plaf.BorderUIResource;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.DimensionUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

/**
 * Look and Feel de l'application, construit uniquement sur le JDK.
 *
 * Metal sert de base car il est identique sur Windows, macOS et Linux et
 * n'ecrase pas les couleurs demandees. Les composants visibles (boutons,
 * champs, listes, tableaux, defilement) ont leur propre delegue; ce qui reste,
 * comme le selecteur de fichiers, herite des couleurs et de la police.
 */
public final class SignLookAndFeel extends MetalLookAndFeel {

    /** A construire avant l'initialisation: Metal lit son theme de facon statique. */
    public SignLookAndFeel() {
        setCurrentTheme(new Colors());
    }

    @Override
    public String getName() {
        return "Signalisation";
    }

    @Override
    public String getID() {
        return "Signalisation";
    }

    @Override
    public String getDescription() {
        return "Apparence inspiree de la signalisation des parkings";
    }

    @Override
    protected void initClassDefaults(UIDefaults t) {
        super.initClassDefaults(t);
        t.put("LabelUI", SignLabelUI.class.getName());
        t.put("ButtonUI", SignButtonUI.class.getName());
        t.put("ToggleButtonUI", SignButtonUI.class.getName());
        t.put("TextFieldUI", SignTextFieldUI.class.getName());
        t.put("PasswordFieldUI", SignPasswordFieldUI.class.getName());
        t.put("ComboBoxUI", SignComboBoxUI.class.getName());
        t.put("ScrollBarUI", SignScrollBarUI.class.getName());
    }

    @Override
    protected void initComponentDefaults(UIDefaults t) {
        super.initComponentDefaults(t);
        t.put("ClassLoader", SignLookAndFeel.class.getClassLoader());
        // Meme lissage pour les champs de saisie que pour le reste du texte.
        t.put(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        ColorUIResource paper = new ColorUIResource(Theme.PAPER);
        ColorUIResource ink = new ColorUIResource(Theme.INK);
        ColorUIResource tint = new ColorUIResource(Theme.SIGN_TINT);
        ColorUIResource rule = new ColorUIResource(Theme.RULE);
        for (String key : new String[]{"Panel", "Viewport", "ScrollPane", "List", "Table", "TextField",
                "PasswordField", "ComboBox", "CheckBox", "OptionPane", "FileChooser", "SplitPane"}) {
            t.put(key + ".background", paper);
            t.put(key + ".foreground", ink);
        }
        for (String key : new String[]{"List", "Table", "ComboBox"}) {
            t.put(key + ".selectionBackground", tint);
            t.put(key + ".selectionForeground", ink);
        }
        for (String key : new String[]{"TextField", "PasswordField"}) {
            t.put(key + ".selectionBackground", new ColorUIResource(0xBCD3F0));
            t.put(key + ".selectionForeground", ink);
            t.put(key + ".caretForeground", new ColorUIResource(Theme.SIGN));
            t.put(key + ".inactiveForeground", new ColorUIResource(Theme.INK_SOFT));
        }
        t.put("Table.gridColor", rule);
        t.put("Table.focusCellHighlightBorder", new BorderUIResource(BorderFactory.createEmptyBorder()));
        t.put("Button.rollover", Boolean.TRUE);
        t.put("ToggleButton.rollover", Boolean.TRUE);
        t.put("CheckBox.icon", new CheckIcon());
        t.put("CheckBox.rollover", Boolean.TRUE);
        t.put("ScrollBar.width", 12);
        t.put("ScrollBar.minimumThumbSize", new DimensionUIResource(12, 28));
        t.put("ScrollPane.border", new BorderUIResource(BorderFactory.createLineBorder(Theme.RULE)));
        t.put("ToolTip.background", ink);
        t.put("ToolTip.foreground", paper);
        t.put("ToolTip.border", new BorderUIResource(BorderFactory.createEmptyBorder(7, 10, 5, 10)));

        // Le JDK 21 ne fournit plus de traduction francaise de Swing.
        String[][] texts = {
            {"OptionPane.yesButtonText", "Oui"}, {"OptionPane.noButtonText", "Non"},
            {"OptionPane.cancelButtonText", "Annuler"}, {"OptionPane.okButtonText", "OK"},
            {"FileChooser.saveButtonText", "Enregistrer"}, {"FileChooser.cancelButtonText", "Annuler"},
            {"FileChooser.saveDialogTitleText", "Enregistrer sous"},
            {"FileChooser.saveInLabelText", "Dossier\u00A0:"},
            {"FileChooser.lookInLabelText", "Dossier\u00A0:"},
            {"FileChooser.fileNameLabelText", "Nom du fichier\u00A0:"},
            {"FileChooser.filesOfTypeLabelText", "Type de fichier\u00A0:"},
            {"FileChooser.acceptAllFileFilterText", "Tous les fichiers"},
            {"FileChooser.upFolderToolTipText", "Dossier parent"},
            {"FileChooser.homeFolderToolTipText", "Dossier personnel"},
            {"FileChooser.newFolderToolTipText", "Nouveau dossier"},
            {"FileChooser.listViewButtonToolTipText", "Liste"},
            {"FileChooser.detailsViewButtonToolTipText", "D\u00E9tails"},
            {"FileChooser.saveButtonToolTipText", "Enregistrer le fichier"},
            {"FileChooser.cancelButtonToolTipText", "Fermer sans enregistrer"},
        };
        for (String[] pair : texts) {
            t.put(pair[0], pair[1]);
        }
    }

    /** Couleurs et polices transmises aux composants Metal qui n'ont pas de delegue propre. */
    private static final class Colors extends DefaultMetalTheme {
        private static final ColorUIResource SIGN = new ColorUIResource(Theme.SIGN);
        private static final ColorUIResource TINT = new ColorUIResource(Theme.SIGN_TINT);
        private static final ColorUIResource PAPER = new ColorUIResource(Theme.PAPER);
        private static final ColorUIResource RULE = new ColorUIResource(Theme.RULE);
        private static final ColorUIResource OUTLINE = new ColorUIResource(Theme.OUTLINE);
        private static final FontUIResource TEXT = new FontUIResource(Theme.text(14));
        private static final FontUIResource SMALL = new FontUIResource(Theme.text(13));

        @Override public String getName() { return "Signalisation"; }
        @Override protected ColorUIResource getPrimary1() { return SIGN; }
        @Override protected ColorUIResource getPrimary2() { return TINT; }
        @Override protected ColorUIResource getPrimary3() { return TINT; }
        @Override protected ColorUIResource getSecondary1() { return OUTLINE; }
        @Override protected ColorUIResource getSecondary2() { return RULE; }
        @Override protected ColorUIResource getSecondary3() { return PAPER; }
        @Override protected ColorUIResource getBlack() { return new ColorUIResource(Theme.INK); }
        @Override public FontUIResource getControlTextFont() { return TEXT; }
        @Override public FontUIResource getSystemTextFont() { return TEXT; }
        @Override public FontUIResource getUserTextFont() { return TEXT; }
        @Override public FontUIResource getMenuTextFont() { return TEXT; }
        @Override public FontUIResource getWindowTitleFont() { return TEXT; }
        @Override public FontUIResource getSubTextFont() { return SMALL; }
    }

    private static final class CheckIcon implements Icon {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            AbstractButton b = (AbstractButton) c;
            Graphics2D g2 = Text.prepare(g);
            boolean on = b.isSelected();
            boolean active = b.getModel().isRollover() || Theme.focusVisible(b);
            if (Theme.focusVisible(b)) {
                g2.setColor(new Color(0xBCD3F0));
                g2.fillRoundRect(x, y, 20, 20, 9, 9);
            }
            g2.setColor(on ? Theme.SIGN : active ? Theme.SIGN : Theme.OUTLINE);
            g2.fillRoundRect(x + 1, y + 1, 18, 18, 6, 6);
            if (!on) {
                g2.setColor(Theme.PAPER);
                g2.fillRoundRect(x + 2, y + 2, 16, 16, 5, 5);
            } else {
                g2.setColor(Theme.PAPER);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D.Float check = new Path2D.Float();
                check.moveTo(x + 5.5f, y + 10.5f);
                check.lineTo(x + 8.7f, y + 13.6f);
                check.lineTo(x + 14.5f, y + 6.8f);
                g2.draw(check);
            }
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 24;
        }

        @Override
        public int getIconHeight() {
            return 20;
        }
    }
}
