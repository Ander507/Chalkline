package dev.ander507.chalkline.ui;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** A scrolling list. Only visible rows are drawn, so tens of thousands of entries are fine. */
public final class ListBox<T> extends Widget {
    /** Draws one row's content inside the given area. */
    @FunctionalInterface
    public interface RowRenderer<T> {
        void draw(Ui ui, T item, int x, int y, int w, boolean hovered);
    }

    /** Handles a click that carries modifiers; column is the distance from the row's right edge. */
    public record Click<T>(T item, int index, int fromRight, int button, boolean twice) { }

    private final List<T> items;
    private final int rowHeight;
    private final RowRenderer<T> renderer;
    private java.util.function.Predicate<T> selected = t -> false;
    private Consumer<Click<T>> click = c -> { };
    private BiConsumer<Integer, Integer> reorder;
    private String empty = "";
    private double scroll;
    private int cursor = -1;
    private int lastIndex = -1;
    private long lastClick;
    private int dragFrom = -1, dragTo = -1;
    private boolean dragBar;
    private java.util.function.BiFunction<T, Integer, String> rowTip = (t, r) -> "";

    public ListBox(int x, int y, int w, int h, String id, List<T> items, int rowHeight, RowRenderer<T> renderer) {
        super(x, y, w, h);
        this.id = id;
        this.items = items;
        this.rowHeight = rowHeight;
        this.renderer = renderer;
    }

    public ListBox<T> selected(java.util.function.Predicate<T> p) {
        selected = p;
        return this;
    }

    public ListBox<T> onClick(Consumer<Click<T>> c) {
        click = c;
        return this;
    }

    /** Allows dragging rows; called with the old and new index. Alt-free keyboard equivalent: shift + up/down. */
    public ListBox<T> onReorder(BiConsumer<Integer, Integer> r) {
        reorder = r;
        return this;
    }

    public ListBox<T> empty(String s) {
        empty = s;
        return this;
    }

    public ListBox<T> rowTip(java.util.function.BiFunction<T, Integer, String> f) {
        rowTip = f;
        return this;
    }

    public ListBox<T> reveal(int index) {
        if (index >= 0) {
            cursor = index;
            keepVisible();
        }
        return this;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void adopt(Widget old) {
        if (old instanceof ListBox<?> l) {
            scroll = l.scroll;
            if (cursor < 0) cursor = Math.min(l.cursor, items.size() - 1);
            lastClick = l.lastClick;
            lastIndex = l.lastIndex;
            dragBar = l.dragBar;
            if (l.items.size() == items.size()) {
                dragFrom = l.dragFrom;
                dragTo = l.dragTo;
            }
            clamp();
        }
    }

    private double maxScroll() {
        return Math.max(0, items.size() * (double) rowHeight - (h - 2));
    }

    private void clamp() {
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
    }

    private int indexAt(double my) {
        int i = (int) Math.floor((my - y - 1 + scroll) / rowHeight);
        return i >= 0 && i < items.size() ? i : -1;
    }

    @Override
    public void render(Ui ui, boolean hovered, boolean focused) {
        ui.frame(x, y, w, h, Ui.WELL, focused ? Ui.CYAN : Ui.LINE);
        if (items.isEmpty()) {
            List<String> l = Ui.wrap(ui.c, empty, w - 24);
            int ty = y + Math.max(8, h / 2 - l.size() * 5);
            for (String s : l) {
                ui.centered(s, x + w / 2, ty, w - 8, Ui.FAINT);
                ty += 10;
            }
            return;
        }
        clamp();
        ui.c.pushClip(x + 1, y + 1, x + w - 1, y + h - 1);
        int first = (int) (scroll / rowHeight), hover = hovered ? indexAt(ui.mouseY) : -1;
        boolean bar = maxScroll() > 0;
        for (int i = first; i < items.size(); i++) {
            int ry = y + 1 + (int) Math.round(i * (double) rowHeight - scroll);
            if (ry >= y + h - 1) break;
            T item = items.get(i);
            int rw = w - 2 - (bar ? 4 : 0);
            boolean sel = selected.test(item);
            if (sel) ui.c.fill(x + 1, ry, x + 1 + rw, ry + rowHeight, 0xFF1E2F35);
            else if (i == hover) ui.c.fill(x + 1, ry, x + 1 + rw, ry + rowHeight, Ui.RAISED);
            if (sel) ui.c.fill(x + 1, ry, x + 3, ry + rowHeight, Ui.CYAN);
            if (focused && i == cursor) ui.border(x + 1, ry, rw, rowHeight, Ui.FAINT);
            renderer.draw(ui, item, x + 6, ry, rw - 9, i == hover);
            if (dragFrom >= 0 && dragTo == i && dragTo != dragFrom) {
                int ly = dragTo > dragFrom ? ry + rowHeight - 1 : ry;
                ui.c.fill(x + 1, ly, x + 1 + rw, ly + 1, Ui.CYAN);
            }
        }
        ScrollBar.draw(ui, x + w - 4, y + 2, h - 4, scroll, h - 2, items.size() * (double) rowHeight);
        ui.c.popClip();
    }

    @Override
    public boolean press(double mx, double my, int button) {
        if (maxScroll() > 0 && mx >= x + w - 6) {
            dragBar = true;
            drag(mx, my);
            return true;
        }
        int i = indexAt(my);
        if (i < 0) return false;
        cursor = i;
        long now = System.currentTimeMillis();
        boolean twice = i == lastIndex && now - lastClick < 350;
        lastIndex = i;
        lastClick = twice ? 0 : now;
        if (reorder != null && button == 0) dragFrom = dragTo = i;
        click.accept(new Click<>(items.get(i), i, (int) (x + w - (maxScroll() > 0 ? 8 : 4) - mx), button, twice));
        return true;
    }

    @Override
    public void drag(double mx, double my) {
        if (dragBar) {
            scroll = (my - y - 6) / Math.max(1, h - 12) * maxScroll();
            clamp();
        } else if (dragFrom >= 0) {
            int i = indexAt(Math.max(y + 2, Math.min(y + h - 3, my)));
            if (i >= 0) dragTo = i;
        }
    }

    @Override
    public void release() {
        dragBar = false;
        int from = dragFrom, to = dragTo;
        dragFrom = dragTo = -1;
        if (from >= 0 && to >= 0 && from != to) reorder.accept(from, to);
    }

    @Override
    public boolean scroll(double mx, double my, double amount) {
        scroll -= amount * rowHeight * 2;
        clamp();
        return true;
    }

    private void keepVisible() {
        double top = cursor * (double) rowHeight;
        if (top < scroll) scroll = top;
        if (top + rowHeight > scroll + h - 2) scroll = top + rowHeight - h + 2;
    }

    @Override
    public boolean key(Key key, boolean shift, boolean ctrl) {
        if (items.isEmpty()) return false;
        int page = Math.max(1, h / rowHeight - 1);
        int to = switch (key) {
            case UP -> cursor - 1;
            case DOWN -> cursor + 1;
            case PAGE_UP -> cursor - page;
            case PAGE_DOWN -> cursor + page;
            case HOME -> 0;
            case END -> items.size() - 1;
            default -> Integer.MIN_VALUE;
        };
        if (to != Integer.MIN_VALUE) {
            to = Math.max(0, Math.min(items.size() - 1, to));
            int from = cursor;
            cursor = to;
            keepVisible();
            if (shift && reorder != null && from >= 0) {
                if (from != to) reorder.accept(from, to);
            } else {
                click.accept(new Click<>(items.get(to), to, w, 0, false));
            }
            return true;
        }
        if ((key == Key.ENTER || key == Key.SPACE) && cursor >= 0 && cursor < items.size()) {
            click.accept(new Click<>(items.get(cursor), cursor, w, 0, key == Key.ENTER));
            return true;
        }
        return false;
    }

    @Override
    public String tipAt(double mx, double my) {
        int i = indexAt(my);
        return i < 0 ? "" : rowTip.apply(items.get(i), (int) (x + w - (maxScroll() > 0 ? 8 : 4) - mx));
    }
}
