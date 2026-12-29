package com.parking.client.view;

import com.parking.client.view.ui.Bay;
import com.parking.client.view.ui.SignScrollBarUI;
import com.parking.client.view.ui.Text;
import com.parking.client.view.ui.Theme;
import com.parking.common.dto.ParkingStatusDto;

import javax.swing.AbstractListModel;
import javax.swing.BorderFactory;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * Panneau de jalonnement: la liste des parkings telle qu'elle apparait a
 * l'entree d'une ville, avec le nombre de places libres ou "Complet".
 * Chaque parking montre aussi ses places a l'echelle commune du panneau.
 *
 * C'est une JList: selection, clavier et lecteurs d'ecran restent ceux de Swing.
 */
final class ParkingBoard extends JPanel {

    static final int ROW_HEIGHT = 88;
    /** Taux a partir duquel l'afficheur passe au jaune. */
    private static final double TIGHT = 0.8;
    private static final int EDGE = 14;
    private static final int LEGEND = 44;
    private static final int DISPLAY_WIDTH = 124;
    private static final int DISPLAY_HEIGHT = 54;
    private static final int SIDE = 18;

    private final Items items = new Items();
    private final JList<ParkingStatusDto> list = new JList<>(items);
    private transient Runnable onSelection = () -> { };
    private boolean updating;
    private int hovered = -1;
    private int largestTotal;
    private String emptyTitle = "";
    private String emptyBody = "";

    ParkingBoard() {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(Theme.pad(EDGE, EDGE, LEGEND, EDGE));

        list.setOpaque(false);
        list.setCellRenderer(new Row());
        list.setFixedCellHeight(ROW_HEIGHT);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.getAccessibleContext().setAccessibleName("Parkings");
        list.addListSelectionListener(e -> {
            // Les filets dependent des lignes voisines: JList ne redessine que les lignes changees.
            list.repaint();
            if (!e.getValueIsAdjusting() && !updating) {
                onSelection.run();
            }
        });
        MouseAdapter hover = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                setHovered(rowAt(e));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                setHovered(-1);
            }
        };
        list.addMouseListener(hover);
        list.addMouseMotionListener(hover);

        JScrollPane scroll = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setOpaque(false);
        scroll.getVerticalScrollBar().putClientProperty(SignScrollBarUI.ON_SIGN, true);
        scroll.getVerticalScrollBar().setUnitIncrement(ROW_HEIGHT / 3);
        add(scroll, BorderLayout.CENTER);
    }

    // ------------------------------------------------------------------
    // Donnees et selection
    // ------------------------------------------------------------------

    /** Remplace les lignes; le parking selectionne le reste s'il est toujours present. */
    void setParkings(List<ParkingStatusDto> parkings) {
        ParkingStatusDto before = selected();
        updating = true;
        int previousSize = items.rows.size();
        items.replace(parkings);
        largestTotal = parkings.stream().mapToInt(ParkingStatusDto::getTotalPlaces).max().orElse(0);
        int index = before == null ? -1 : indexOf(before.getParkingId());
        if (index < 0 && !parkings.isEmpty()) {
            // Le volet de detail a toujours un sujet des qu'un parking est affiche.
            index = 0;
        }
        if (index < 0) {
            list.clearSelection();
        } else if (index != list.getSelectedIndex()) {
            list.setSelectedIndex(index);
        }
        updating = false;
        if (previousSize != parkings.size()) {
            revalidate();
        }
        repaint();
        onSelection.run();
    }

    void setEmptyMessage(String title, String body) {
        emptyTitle = title;
        emptyBody = body;
    }

    ParkingStatusDto selected() {
        int i = list.getSelectedIndex();
        return i >= 0 && i < items.rows.size() ? items.rows.get(i) : null;
    }

    private int indexOf(String parkingId) {
        for (int i = 0; i < items.rows.size(); i++) {
            if (items.rows.get(i).getParkingId().equals(parkingId)) {
                return i;
            }
        }
        return -1;
    }

    void onSelection(Runnable listener) {
        onSelection = listener;
    }

    /** Double-clic ou Entree sur un parking. */
    void onOpen(Runnable listener) {
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && rowAt(e) >= 0) {
                    listener.run();
                }
            }
        });
        list.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER && selected() != null) {
                    e.consume();
                    listener.run();
                }
            }
        });
    }

    private int rowAt(MouseEvent e) {
        int i = list.locationToIndex(e.getPoint());
        return i >= 0 && list.getCellBounds(i, i).contains(e.getPoint()) ? i : -1;
    }

    private void setHovered(int row) {
        if (row != hovered) {
            hovered = row;
            list.repaint();
        }
    }

    // ------------------------------------------------------------------
    // Dessin du panneau
    // ------------------------------------------------------------------

    @Override
    public Dimension getPreferredSize() {
        int rows = Math.max(items.rows.size(), 2);
        return new Dimension(520, EDGE + rows * ROW_HEIGHT + LEGEND);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(420, EDGE + ROW_HEIGHT + LEGEND);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = Text.prepare(g);
        int w = getWidth();
        int h = getHeight();
        g2.setColor(Theme.SIGN);
        g2.fill(new RoundRectangle2D.Float(0, 0, w, h, 26, 26));
        // Listel blanc des panneaux routiers.
        g2.setColor(Color.WHITE);
        g2.setStroke(new BasicStroke(2f));
        g2.draw(new RoundRectangle2D.Float(6, 6, w - 12, h - 12, 17, 17));

        if (items.rows.isEmpty()) {
            Font title = Theme.bold(20);
            Text.draw(g2, title, emptyTitle, EDGE + SIDE, EDGE + 46);
            Text.draw(g2, Theme.text(14), emptyBody, EDGE + SIDE, EDGE + 74);
        } else {
            if (h < getPreferredSize().height) {
                // La liste defile: un filet la separe de la legende.
                g2.setColor(new Color(255, 255, 255, 90));
                g2.fill(new Rectangle2D.Float(EDGE + SIDE, h - LEGEND, w - 2f * (EDGE + SIDE), 1));
            }
            paintLegend(g2, EDGE + SIDE, h - LEGEND + 6);
        }
        g2.dispose();
    }

    private void paintLegend(Graphics2D g, int x, int y) {
        Font font = Theme.text(13);
        String[] names = {"Occupée", "Réservée", "Libre"};
        for (int i = 0; i < names.length; i++) {
            Bay.paintStrip(g, x, y + 3, 15, 10, i == 0 ? 1 : 0, i == 1 ? 1 : 0, 1,
                    line(false), Color.WHITE, Theme.RESERVED);
            g.setColor(Color.WHITE);
            Text.draw(g, font, names[i], x + 18, Text.centeredBaseline(font, y, 22));
            x += 18 + Math.round(Text.width(font, names[i])) + 22;
        }
    }

    private static Color line(boolean selected) {
        return selected ? new Color(0x8DAFD9) : new Color(0x9DBCE2);
    }

    static String describe(ParkingStatusDto p) {
        String free = !online(p) ? "hors ligne"
                : p.getAvailablePlaces() <= 0 ? "complet"
                : Labels.count(p.getAvailablePlaces(), "place libre", "places libres")
                        + " sur " + p.getTotalPlaces();
        return p.getName() + ", " + p.getCity() + ", " + free;
    }

    static boolean online(ParkingStatusDto p) {
        return "ONLINE".equals(p.getAgentStatus());
    }

    private static final class Items extends AbstractListModel<ParkingStatusDto> {
        private transient List<ParkingStatusDto> rows = List.of();

        void replace(List<ParkingStatusDto> next) {
            int before = rows.size();
            rows = List.copyOf(next);
            if (before > 0) {
                fireContentsChanged(this, 0, before - 1);
            }
            if (rows.size() > before) {
                fireIntervalAdded(this, before, rows.size() - 1);
            } else if (rows.size() < before) {
                fireIntervalRemoved(this, rows.size(), before - 1);
            }
        }

        @Override
        public int getSize() {
            return rows.size();
        }

        @Override
        public ParkingStatusDto getElementAt(int index) {
            return rows.get(index);
        }
    }

    /** Une ligne du panneau: nom et ville, places a l'echelle, afficheur lumineux. */
    private final class Row extends JPanel implements ListCellRenderer<ParkingStatusDto> {

        private transient ParkingStatusDto parking;
        private boolean selected;
        private boolean ruled;
        private boolean hover;

        Row() {
            setOpaque(false);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends ParkingStatusDto> l, ParkingStatusDto value,
                                                      int index, boolean isSelected, boolean focus) {
            parking = value;
            selected = isSelected;
            hover = index == hovered && !isSelected;
            // Pas de filet au contact de la ligne selectionnee: son fond blanc suffit.
            ruled = index > 0 && !isSelected && l.getSelectedIndex() != index - 1;
            getAccessibleContext().setAccessibleName(describe(value));
            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = Text.prepare(graphics);
            int w = getWidth();
            int h = getHeight();
            boolean online = online(parking);
            Color ink = selected ? Theme.SIGN : Color.WHITE;

            if (selected) {
                g.setColor(Color.WHITE);
                g.fill(new RoundRectangle2D.Float(2, 2, w - 4, h - 4, 12, 12));
                if (Theme.focusVisible(list)) {
                    g.setColor(Theme.RESERVED);
                    g.setStroke(new BasicStroke(3f));
                    g.draw(new RoundRectangle2D.Float(3.5f, 3.5f, w - 7, h - 7, 10, 10));
                }
            } else if (hover) {
                g.setColor(new Color(255, 255, 255, 28));
                g.fill(new RoundRectangle2D.Float(2, 2, w - 4, h - 4, 12, 12));
            }
            if (ruled) {
                g.setColor(new Color(255, 255, 255, 90));
                g.fill(new Rectangle2D.Float(SIDE, 0, w - 2 * SIDE, 1));
            }

            int room = w - 2 * SIDE - DISPLAY_WIDTH - 24;
            Font name = Theme.bold(20);
            Font city = Theme.text(14);
            String shownName = Text.clip(name, parking.getName(), room);
            g.setColor(ink);
            Text.draw(g, name, shownName, SIDE, 34);
            float cityX = SIDE + Text.width(name, shownName) + 12;
            float cityRoom = SIDE + room - cityX;
            if (cityRoom > 40) {
                Text.draw(g, city, Text.clip(city, parking.getCity(), cityRoom), cityX, 34);
            }

            Color occupied = online ? ink : line(selected);
            Color reserved = !online ? line(selected)
                    : selected ? new Color(0xF2A900) : Theme.RESERVED;
            Bay.paintStrip(g, SIDE, 48, 22, Bay.unit(largestTotal, room),
                    parking.getOccupiedPlaces(), parking.getReservedPlaces(), parking.getTotalPlaces(),
                    line(selected), occupied, reserved);

            paintDisplay(g, w - SIDE - DISPLAY_WIDTH, (h - DISPLAY_HEIGHT) / 2, online);
            g.dispose();
        }

        private void paintDisplay(Graphics2D g, int x, int y, boolean online) {
            g.setColor(Theme.DISPLAY);
            g.fill(new RoundRectangle2D.Float(x, y, DISPLAY_WIDTH, DISPLAY_HEIGHT, 10, 10));
            int free = parking.getAvailablePlaces();
            int taken = parking.getOccupiedPlaces() + parking.getReservedPlaces();
            boolean tight = taken >= parking.getTotalPlaces() * TIGHT;
            String text = !online ? "Hors ligne" : free <= 0 ? "Complet" : String.valueOf(free);
            Font font = !online ? Theme.semibold(17) : free <= 0 ? Theme.bold(23) : Theme.bold(38);
            g.setColor(!online ? Theme.DISPLAY_OFF : free <= 0 ? Theme.DISPLAY_FULL
                    : tight ? Theme.DISPLAY_TIGHT : Theme.DISPLAY_FREE);
            // Les nombres sont cales a droite, comme sur un afficheur; les mots sont centres.
            float tx = online && free > 0
                    ? x + DISPLAY_WIDTH - 18 - Text.width(font, text)
                    : x + (DISPLAY_WIDTH - Text.width(font, text)) / 2f;
            Text.draw(g, font, text, tx, Text.centeredBaseline(font, y, DISPLAY_HEIGHT));
        }
    }
}
