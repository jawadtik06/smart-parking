package com.parking.client.view.ui;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.border.Border;
import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.InputStream;
import java.util.List;

/**
 * Charte graphique partagee par toutes les vues: couleurs, typographie et
 * fabriques de composants.
 *
 * Le parti pris vient de la signalisation routiere: bleu des panneaux de
 * parking, blanc du marquage au sol, jaune du marquage temporaire, et la
 * police Overpass (derivee de Highway Gothic, l'alphabet des panneaux).
 * L'apparence des composants Swing standards est definie une seule fois dans
 * {@link SignLookAndFeel}; les vues n'ont donc aucun style a appliquer.
 */
public final class Theme {

    // ----- Couleurs -----
    /** Fond des pages. */
    public static final Color PAPER        = Color.WHITE;
    /** Texte principal. */
    public static final Color INK          = new Color(0x17202B);
    /** Texte secondaire (contraste superieur a 6:1 sur fond blanc). */
    public static final Color INK_SOFT     = new Color(0x55616F);
    /** Filets de separation. */
    public static final Color RULE         = new Color(0xDCE1E6);
    /** Contour des champs et des boutons secondaires. */
    public static final Color OUTLINE      = new Color(0x848F9B);
    /** Bleu des panneaux de parking. */
    public static final Color SIGN         = new Color(0x0B4DA2);
    public static final Color SIGN_DEEP    = new Color(0x083A7C);
    /** Teinte claire du bleu: selection et survol. */
    public static final Color SIGN_TINT    = new Color(0xE4EDF8);
    /** Panneau eteint: serveur injoignable. */
    public static final Color SIGN_OFF     = new Color(0x5C6875);
    /** Jaune du marquage temporaire: place reservee. */
    public static final Color RESERVED     = new Color(0xFFC21A);
    public static final Color FREE         = new Color(0x0A7A50);
    public static final Color FULL         = new Color(0xBE2A1D);
    public static final Color FULL_TINT    = new Color(0xFCEBE8);

    // ----- Afficheur lumineux du panneau -----
    public static final Color DISPLAY       = new Color(0x061A38);
    public static final Color DISPLAY_FREE  = new Color(0x6BE8AE);
    public static final Color DISPLAY_TIGHT = new Color(0xFFCB45);
    public static final Color DISPLAY_FULL  = new Color(0xFF8D78);
    public static final Color DISPLAY_OFF   = new Color(0xA9B7C9);

    // ----- Mesures -----
    /** Marge des pages. */
    public static final int PAGE = 32;
    /** Hauteur commune des champs et des boutons. */
    public static final int CONTROL_HEIGHT = 38;
    /** Largeur du volet de detail. */
    public static final int DETAIL_WIDTH = 300;
    static final int CONTROL_ARC = 10;

    // ----- Typographie -----
    private static final Font REGULAR  = load("Overpass-Regular.ttf", Font.PLAIN);
    private static final Font SEMIBOLD = load("Overpass-SemiBold.ttf", Font.BOLD);
    private static final Font BOLD     = load("Overpass-Bold.ttf", Font.BOLD);

    /** Role d'un bouton; determine son apparence dans {@link SignButtonUI}. */
    public enum Kind { PRIMARY, SECONDARY, QUIET, DANGER, NAV }

    private static boolean keyboardMode;

    private Theme() {
    }

    /** Installe l'apparence de l'application. A appeler sur l'EDT avant toute fenetre. */
    public static void install() {
        try {
            UIManager.setLookAndFeel(new SignLookAndFeel());
        } catch (UnsupportedLookAndFeelException e) {
            throw new IllegalStateException(e);
        }
        // L'anneau de focus n'apparait que si l'utilisateur navigue au clavier.
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            if (event.getID() == KeyEvent.KEY_PRESSED) {
                keyboardMode = true;
            } else if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                keyboardMode = false;
            }
        }, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
    }

    /** Vrai si le composant a le focus et que l'utilisateur navigue au clavier. */
    public static boolean focusVisible(Component c) {
        return keyboardMode && c.isFocusOwner();
    }

    private static Font load(String file, int fallbackStyle) {
        try (InputStream in = Theme.class.getResourceAsStream("fonts/" + file)) {
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (Exception e) {
            // Ressource absente ou illisible: la police logique du JDK prend le relais.
            return new Font(Font.SANS_SERIF, fallbackStyle, 1);
        }
    }

    public static Font text(float size) {
        return REGULAR.deriveFont(size);
    }

    public static Font semibold(float size) {
        return SEMIBOLD.deriveFont(size);
    }

    public static Font bold(float size) {
        return BOLD.deriveFont(size);
    }

    // ------------------------------------------------------------------
    // Fabriques
    // ------------------------------------------------------------------

    public static JButton button(String text, Kind kind) {
        JButton b = new JButton(text);
        style(b, kind);
        return b;
    }

    static void style(AbstractButton b, Kind kind) {
        b.putClientProperty(SignButtonUI.KIND, kind);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** Titre de page: la phrase qui resume la vue. */
    public static JLabel headline(String text) {
        return label(text, bold(28), INK);
    }

    public static JLabel title(String text) {
        return label(text, bold(20), INK);
    }

    public static JLabel subtitle(String text) {
        return label(text, semibold(16), INK);
    }

    public static JLabel soft(String text) {
        return label(text, text(14), INK_SOFT);
    }

    public static JLabel label(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        return l;
    }

    /** Etiquette d'un champ, placee au-dessus de celui-ci et liee pour l'accessibilite. */
    public static JLabel fieldLabel(String text, Component field) {
        JLabel l = label(text, semibold(13), INK);
        l.setLabelFor(field);
        return l;
    }

    /** Defilement sans bordure sur fond de page. */
    public static JScrollPane scroll(JComponent view) {
        JScrollPane scroll = new JScrollPane(view);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(PAPER);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        return scroll;
    }

    public static Border pad(int top, int left, int bottom, int right) {
        return BorderFactory.createEmptyBorder(top, left, bottom, right);
    }

    public static Border ruleBelow() {
        return BorderFactory.createMatteBorder(0, 0, 1, 0, RULE);
    }

    /** Icones de fenetre: le panneau P, a toutes les tailles demandees par les bureaux. */
    public static List<Image> windowIcons() {
        return List.of(RoadSign.PARKING.image(16), RoadSign.PARKING.image(32),
                RoadSign.PARKING.image(48), RoadSign.PARKING.image(128));
    }
}
