package com.parking.client.view.ui;

import javax.swing.AbstractAction;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.LayoutFocusTraversalPolicy;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.geom.RoundRectangle2D;

/**
 * Demande de confirmation affichee dans la fenetre elle-meme.
 *
 * Remplace JOptionPane: un JDialog modal n'obtient pas toujours le focus
 * clavier sous XWayland/WSLg (voir ModalEventPump), alors que ce panneau
 * reste dans la fenetre qui l'a deja. Entree confirme (sauf action
 * destructive), Echap abandonne.
 */
public final class Sheet extends JPanel {

    private static final int TEXT_WIDTH = 400;

    private final transient JRootPane root;
    private final transient JButton previousDefault;
    private final transient Component previousFocus;

    /** Contenu d'une demande: la question, ses consequences et les deux reponses. */
    public record Request(String title, String body, String confirm, Theme.Kind kind, String cancel,
                          Runnable onConfirm, Runnable onCancel) {
        public Request(String title, String body, String confirm, Runnable onConfirm) {
            this(title, body, confirm, Theme.Kind.PRIMARY, "Annuler", onConfirm, () -> { });
        }
    }

    public static void ask(Component owner, Request request) {
        JRootPane root = SwingUtilities.getRootPane(owner);
        if (root.getGlassPane() instanceof Sheet open && open.isVisible()) {
            open.close();
        }
        Sheet sheet = new Sheet(root, request);
        root.setGlassPane(sheet);
        sheet.setVisible(true);
        root.getDefaultButton().requestFocusInWindow();
    }

    private Sheet(JRootPane root, Request r) {
        super(new GridBagLayout());
        this.root = root;
        this.previousDefault = root.getDefaultButton();
        this.previousFocus = SwingUtilities.getWindowAncestor(root) == null ? null
                : SwingUtilities.getWindowAncestor(root).getMostRecentFocusOwner();
        setOpaque(false);
        // Le contenu masque ne recoit ni la souris ni la tabulation.
        addMouseListener(new MouseAdapter() { });
        addMouseMotionListener(new MouseAdapter() { });
        setCursor(Cursor.getDefaultCursor());
        setFocusCycleRoot(true);
        setFocusTraversalPolicy(new LayoutFocusTraversalPolicy());

        JPanel card = new JPanel(new BorderLayout(0, 10)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = Text.prepare(g);
                g2.setColor(Theme.PAPER);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 18, 18));
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(Theme.pad(26, 28, 24, 28));
        card.add(new Paragraph(r.title(), TEXT_WIDTH, Theme.bold(20), Theme.INK), BorderLayout.NORTH);
        card.add(new Paragraph(r.body(), TEXT_WIDTH), BorderLayout.CENTER);

        JButton cancel = Theme.button(r.cancel(), Theme.Kind.SECONDARY);
        JButton confirm = Theme.button(r.confirm(), r.kind());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.setOpaque(false);
        buttons.setBorder(Theme.pad(14, 0, 0, 0));
        buttons.add(cancel);
        buttons.add(Box.createHorizontalStrut(10));
        buttons.add(confirm);
        card.add(buttons, BorderLayout.SOUTH);
        add(card);

        confirm.addActionListener(e -> {
            close();
            r.onConfirm().run();
        });
        cancel.addActionListener(e -> {
            close();
            r.onCancel().run();
        });
        getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        getActionMap().put("cancel", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                cancel.doClick();
            }
        });
        // Une action destructive demande un geste explicite: Entree la refuse.
        root.setDefaultButton(r.kind() == Theme.Kind.DANGER ? cancel : confirm);
        getAccessibleContext().setAccessibleName(r.title());
    }

    private void close() {
        setVisible(false);
        root.setDefaultButton(previousDefault);
        if (previousFocus != null) {
            previousFocus.requestFocusInWindow();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(new Color(6, 26, 56, 130));
        g.fillRect(0, 0, getWidth(), getHeight());
    }
}
