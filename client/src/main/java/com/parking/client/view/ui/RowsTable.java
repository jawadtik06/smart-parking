package com.parking.client.view.ui;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyboardFocusManager;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Tableau d'objets: les colonnes sont decrites par des fonctions, la selection
 * et le tri survivent aux rafraichissements periodiques, et rien n'est redessine
 * lorsque les donnees recues sont identiques.
 */
public final class RowsTable<T> extends JTable {

    private static final int ROW = 42;

    /** Description d'une colonne; les fonctions recoivent l'objet de la ligne. */
    public static final class Column<T> {
        private final String title;
        private final int width;
        private final Function<T, String> text;
        private Comparator<T> order;
        private Function<T, Icon> icon;
        private Function<T, Color> color = row -> Theme.INK;
        private Font font = Theme.text(14);

        public Column(String title, int width, Function<T, String> text) {
            this.title = title;
            this.width = width;
            this.text = text;
            orderBy(text);
        }

        /** Cle de tri lorsque l'ordre alphabetique du libelle n'a pas de sens. */
        public <K extends Comparable<K>> Column<T> orderBy(Function<T, K> key) {
            this.order = Comparator.comparing(key);
            return this;
        }

        public Column<T> icon(Function<T, Icon> f) {
            this.icon = f;
            return this;
        }

        public Column<T> color(Function<T, Color> f) {
            this.color = f;
            return this;
        }

        public Column<T> strong() {
            this.font = Theme.semibold(14);
            return this;
        }

        public Column<T> soft() {
            this.color = row -> Theme.INK_SOFT;
            return this;
        }
    }

    private static final class Model<T> extends AbstractTableModel {
        private final transient List<Column<T>> columns;
        private transient List<T> rows = List.of();

        Model(List<Column<T>> columns) {
            this.columns = columns;
        }

        @Override
        public int getRowCount() {
            return rows == null ? 0 : rows.size();
        }

        @Override
        public int getColumnCount() {
            return columns.size();
        }

        @Override
        public String getColumnName(int column) {
            return columns.get(column).title;
        }

        /** L'objet de la ligne: le rendu en tire le libelle, le tri en tire la cle. */
        @Override
        public Object getValueAt(int row, int column) {
            return rows.get(row);
        }
    }

    private final transient Model<T> rowsModel;
    private final transient Function<T, String> key;
    private transient Runnable onSelection = () -> { };
    private boolean updating;

    @SafeVarargs
    @SuppressWarnings("varargs")
    public RowsTable(Function<T, String> key, Column<T>... columns) {
        super(new Model<>(List.of(columns)));
        this.rowsModel = typedModel();
        this.key = key;
        setRowHeight(ROW);
        setShowGrid(false);
        setIntercellSpacing(new Dimension(0, 0));
        setFillsViewportHeight(true);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        getTableHeader().setReorderingAllowed(false);
        getTableHeader().setDefaultRenderer(new Header());
        getTableHeader().setPreferredSize(new Dimension(0, 38));
        getTableHeader().setBackground(Theme.PAPER);
        TableRowSorter<Model<T>> sorter = new TableRowSorter<>(rowsModel) {
            @Override
            public void toggleSortOrder(int column) {
                // Troisieme clic: retour a l'ordre d'origine (le plus recent d'abord).
                List<? extends SortKey> keys = getSortKeys();
                if (!keys.isEmpty() && keys.get(0).getColumn() == column
                        && keys.get(0).getSortOrder() == SortOrder.DESCENDING) {
                    setSortKeys(null);
                } else {
                    super.toggleSortOrder(column);
                }
            }
        };
        for (int i = 0; i < columns.length; i++) {
            Column<T> column = columns[i];
            getColumnModel().getColumn(i).setPreferredWidth(column.width);
            getColumnModel().getColumn(i).setCellRenderer(new Cell(column));
            sorter.setComparator(i, column.order);
        }
        sorter.setMaxSortKeys(1);
        setRowSorter(sorter);
        // Tab quitte le tableau au lieu de parcourir ses cellules; les fleches changent de ligne.
        setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        addFocusListener(FieldBorder.REPAINT);
        getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updating) {
                onSelection.run();
            }
        });
    }

    @SuppressWarnings("unchecked")
    private Model<T> typedModel() {
        return (Model<T>) getModel();
    }

    public void onSelection(Runnable listener) {
        this.onSelection = listener;
    }

    /** Remplace les lignes en conservant la ligne selectionnee, identifiee par sa cle. */
    public void setRows(List<T> rows) {
        if (same(rowsModel.rows, rows)) {
            rowsModel.rows = new ArrayList<>(rows);
            return;
        }
        T selected = selected();
        String selectedKey = selected == null ? null : key.apply(selected);
        updating = true;
        rowsModel.rows = new ArrayList<>(rows);
        rowsModel.fireTableDataChanged();
        if (selectedKey != null) {
            select(selectedKey);
        }
        updating = false;
    }

    private boolean same(List<T> a, List<T> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!key.apply(a.get(i)).equals(key.apply(b.get(i)))) {
                return false;
            }
            for (Column<T> c : rowsModel.columns) {
                if (!c.text.apply(a.get(i)).equals(c.text.apply(b.get(i)))) {
                    return false;
                }
            }
        }
        return true;
    }

    public T selected() {
        int view = getSelectedRow();
        return view < 0 ? null : rowsModel.rows.get(convertRowIndexToModel(view));
    }

    public void select(String rowKey) {
        for (int i = 0; i < rowsModel.rows.size(); i++) {
            if (key.apply(rowsModel.rows.get(i)).equals(rowKey)) {
                int view = convertRowIndexToView(i);
                setRowSelectionInterval(view, view);
                return;
            }
        }
    }

    /** Infobulle uniquement lorsque la cellule est tronquee. */
    @Override
    public String getToolTipText(MouseEvent e) {
        int row = rowAtPoint(e.getPoint());
        int col = columnAtPoint(e.getPoint());
        if (row < 0 || col < 0) {
            return null;
        }
        Component c = prepareRenderer(getCellRenderer(row, col), row, col);
        return c.getPreferredSize().width > getColumnModel().getColumn(col).getWidth()
                ? ((JLabel) c).getText() : null;
    }

    private final class Cell extends DefaultTableCellRenderer {
        private final transient Column<T> column;

        Cell(Column<T> column) {
            this.column = column;
            setIconTextGap(10);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean sel,
                                                       boolean focus, int row, int col) {
            super.getTableCellRendererComponent(t, "", sel, false, row, col);
            T item = rowsModel.rows.get(t.convertRowIndexToModel(row));
            setText(column.text.apply(item));
            setFont(column.font);
            setForeground(column.color.apply(item));
            setBackground(sel ? Theme.SIGN_TINT : Theme.PAPER);
            setIcon(column.icon == null ? null : column.icon.apply(item));
            // Barre bleue: la ligne selectionnee repond au clavier.
            boolean bar = sel && col == 0 && t.isFocusOwner();
            setBorder(BorderFactory.createCompoundBorder(Theme.ruleBelow(), bar
                    ? BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(0, 3, 0, 0, Theme.SIGN), Theme.pad(0, 7, 0, 16))
                    : Theme.pad(0, col == 0 ? 10 : 0, 0, 16)));
            return this;
        }
    }

    /** En-tete: libelle discret, fleche dessinee sur la colonne triee. */
    private static final class Header extends JLabel implements TableCellRenderer {
        private SortOrder order = SortOrder.UNSORTED;

        Header() {
            setFont(Theme.semibold(13));
            setForeground(Theme.INK_SOFT);
        }

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean sel,
                                                       boolean focus, int row, int col) {
            setText(String.valueOf(value));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.OUTLINE),
                    Theme.pad(0, col == 0 ? 10 : 0, 0, 16)));
            order = SortOrder.UNSORTED;
            if (t.getRowSorter() != null && !t.getRowSorter().getSortKeys().isEmpty()) {
                RowSorter.SortKey key = t.getRowSorter().getSortKeys().get(0);
                if (key.getColumn() == t.convertColumnIndexToModel(col)) {
                    order = key.getSortOrder();
                }
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (order == SortOrder.UNSORTED) {
                return;
            }
            Graphics2D g2 = Text.prepare(g);
            g2.setColor(Theme.SIGN);
            float x = getInsets().left + Text.width(getFont(), getText()) + 8;
            float y = getHeight() / 2f;
            float d = order == SortOrder.ASCENDING ? 1 : -1;
            Path2D.Float p = new Path2D.Float();
            p.moveTo(x, y + 2.5f * d);
            p.lineTo(x + 8, y + 2.5f * d);
            p.lineTo(x + 4, y - 2.5f * d);
            p.closePath();
            g2.fill(p);
            g2.dispose();
        }
    }
}
