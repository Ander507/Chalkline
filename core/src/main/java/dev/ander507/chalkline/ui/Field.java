package dev.ander507.chalkline.ui;

import java.util.function.Consumer;
import java.util.function.IntPredicate;
import java.util.function.Supplier;

/** Single-line text input with selection and clipboard. */
public final class Field extends Widget {
    private final int max;
    private String value;
    private String committed;
    private int cursor, anchor, scroll;
    private String hint = "";
    private IntPredicate filter = c -> true;
    private Consumer<String> change = s -> { };
    private Consumer<String> commit = s -> { };
    private final Clipboard clipboard;
    private Canvas measure;
    private long blinkFrom = System.currentTimeMillis();

    public record Clipboard(Supplier<String> get, Consumer<String> set) { }

    public Field(int x, int y, int w, String id, String value, int max, Clipboard clipboard) {
        super(x, y, w, Ui.ROW);
        this.id = id;
        this.value = committed = value;
        this.max = max;
        this.clipboard = clipboard;
        cursor = anchor = value.length();
    }

    public Field hint(String s) {
        hint = s;
        return this;
    }

    public Field filter(IntPredicate p) {
        filter = p;
        return this;
    }

    /** Every keystroke. */
    public Field onChange(Consumer<String> c) {
        change = c;
        return this;
    }

    /** Enter was pressed or the field lost focus, and the text differs from before. */
    public Field onCommit(Consumer<String> c) {
        commit = c;
        return this;
    }

    public String value() {
        return value;
    }

    @Override
    public void adopt(Widget old) {
        if (old instanceof Field f && f.value.equals(value)) {
            cursor = Math.min(f.cursor, value.length());
            anchor = Math.min(f.anchor, value.length());
            scroll = f.scroll;
        }
    }

    @Override
    public boolean textInput() {
        return true;
    }

    @Override
    public boolean dirty() {
        return !value.equals(committed);
    }

    @Override
    public void blur() {
        commitNow();
        anchor = cursor;
    }

    private void commitNow() {
        if (value.equals(committed)) return;
        committed = value;
        commit.accept(value);
    }

    @Override
    public void render(Ui ui, boolean hovered, boolean focused) {
        measure = ui.c;
        ui.frame(x, y, w, h, Ui.WELL, focused ? Ui.CYAN : hovered && enabled ? Ui.FAINT : Ui.LINE);
        int inner = w - 8;
        if (value.isEmpty() && !focused) {
            ui.text(hint, x + 4, y + 4, inner, Ui.FAINT);
            return;
        }
        // Keep the cursor in view
        scroll = Math.min(scroll, cursor);
        while (scroll < cursor && ui.c.textWidth(value.substring(scroll, cursor)) > inner - 1) scroll++;
        int end = value.length();
        while (end > scroll && ui.c.textWidth(value.substring(scroll, end)) > inner) end--;
        if (focused && anchor != cursor) {
            int a = clampVisible(Math.min(anchor, cursor), end), b = clampVisible(Math.max(anchor, cursor), end);
            ui.c.fill(x + 4 + width(a), y + 3, x + 4 + width(b), y + 13, Ui.CYAN_DARK);
        }
        ui.text(value.substring(scroll, end), x + 4, y + 4, enabled ? Ui.TEXT : Ui.FAINT);
        if (focused && (System.currentTimeMillis() - blinkFrom) / 500 % 2 == 0) {
            int cx = x + 4 + width(Math.min(cursor, end));
            ui.c.fill(cx, y + 3, cx + 1, y + 13, Ui.TEXT);
        }
    }

    private int clampVisible(int i, int end) {
        return Math.max(scroll, Math.min(i, end));
    }

    private int width(int index) {
        return measure.textWidth(value.substring(scroll, Math.max(scroll, index)));
    }

    private int indexAt(double mx) {
        if (measure == null) return value.length();
        int i = scroll;
        while (i < value.length() && x + 4 + (width(i) + width(i + 1)) / 2.0 < mx) i++;
        return i;
    }

    @Override
    public boolean press(double mx, double my, int button) {
        if (!enabled || button > 1) return false;
        if (button == 1) {
            value = "";
            change.accept(value);
        }
        cursor = anchor = indexAt(mx);
        blinkFrom = System.currentTimeMillis();
        return true;
    }

    @Override
    public void drag(double mx, double my) {
        cursor = indexAt(mx);
    }

    private void replace(String with) {
        int a = Math.min(anchor, cursor), b = Math.max(anchor, cursor);
        StringBuilder clean = new StringBuilder();
        int room = max - (value.length() - (b - a));
        for (int i = 0; i < with.length(); ) {
            int c = with.codePointAt(i);
            i += Character.charCount(c);
            if (c < 32 || c == 127 || c == 0xA7 || !filter.test(c) || clean.length() + Character.charCount(c) > room) continue;
            clean.appendCodePoint(c);
        }
        value = value.substring(0, a) + clean + value.substring(b);
        cursor = anchor = a + clean.length();
        blinkFrom = System.currentTimeMillis();
        change.accept(value);
    }

    private void move(int to, boolean select) {
        cursor = Math.max(0, Math.min(value.length(), to));
        if (!select) anchor = cursor;
        blinkFrom = System.currentTimeMillis();
    }

    private int step(int dir, boolean word) {
        int i = cursor;
        if (dir < 0 && i > 0) {
            i = value.offsetByCodePoints(i, -1);
            if (word) while (i > 0 && value.charAt(i - 1) != ' ') i--;
        } else if (dir > 0 && i < value.length()) {
            i = value.offsetByCodePoints(i, 1);
            if (word) while (i < value.length() && value.charAt(i) != ' ') i++;
        }
        return i;
    }

    @Override
    public boolean key(Key key, boolean shift, boolean ctrl) {
        switch (key) {
            case LEFT -> move(!shift && anchor != cursor ? Math.min(anchor, cursor) : step(-1, ctrl), shift);
            case RIGHT -> move(!shift && anchor != cursor ? Math.max(anchor, cursor) : step(1, ctrl), shift);
            case HOME -> move(0, shift);
            case END -> move(value.length(), shift);
            case BACKSPACE, DELETE -> {
                if (anchor == cursor) cursor = step(key == Key.BACKSPACE ? -1 : 1, ctrl);
                replace("");
            }
            case ENTER -> commitNow();
            case A, C, X, V -> {
                if (!ctrl) return false;
                String selected = value.substring(Math.min(anchor, cursor), Math.max(anchor, cursor));
                if (key == Key.A) {
                    anchor = 0;
                    cursor = value.length();
                } else if (key == Key.V) {
                    replace(clipboard.get().get());
                } else if (!selected.isEmpty()) {
                    clipboard.set().accept(selected);
                    if (key == Key.X) replace("");
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean type(int codePoint) {
        if (!enabled) return false;
        replace(Character.toString(codePoint));
        return true;
    }
}
