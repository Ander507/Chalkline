package dev.ander507.chalkline.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Multi-line plain text. Kept simple: cursor, wrapping, scrolling and clipboard paste, no selection. */
public final class TextArea extends Widget {
    private final int max;
    private final Consumer<String> commit;
    private final Field.Clipboard clipboard;
    private String value;
    private String committed;
    private int cursor;
    private int top;
    private String hint = "";
    private List<int[]> lines = List.of(); // Start and end index of each visual line
    private Canvas measure;

    public TextArea(int x, int y, int w, int h, String id, String value, int max, Field.Clipboard clipboard, Consumer<String> commit) {
        super(x, y, w, h);
        this.id = id;
        this.value = committed = value;
        this.max = max;
        this.clipboard = clipboard;
        this.commit = commit;
        cursor = value.length();
    }

    public TextArea hint(String s) {
        hint = s;
        return this;
    }

    @Override
    public void adopt(Widget old) {
        if (old instanceof TextArea t && t.value.equals(value)) {
            cursor = t.cursor;
            top = t.top;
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
        if (value.equals(committed)) return;
        committed = value;
        commit.accept(value);
    }

    private void layout() {
        lines = new ArrayList<>();
        int width = w - 12, start = 0;
        while (true) {
            int end = start, space = -1;
            while (end < value.length() && value.charAt(end) != '\n' && measure.textWidth(value.substring(start, end + 1)) <= width) {
                if (value.charAt(end) == ' ') space = end;
                end++;
            }
            boolean wrapped = end < value.length() && value.charAt(end) != '\n';
            if (wrapped && space > start) end = space + 1;
            if (wrapped && end == start) end++;
            lines.add(new int[]{start, end});
            if (end >= value.length()) return;
            start = wrapped ? end : end + 1;
            if (start == value.length()) {
                lines.add(new int[]{start, start});
                return;
            }
        }
    }

    private int lineOf(int index) {
        for (int i = lines.size() - 1; i >= 0; i--) if (index >= lines.get(i)[0]) return i;
        return 0;
    }

    private int rows() {
        return Math.max(1, (h - 6) / 10);
    }

    @Override
    public void render(Ui ui, boolean hovered, boolean focused) {
        measure = ui.c;
        layout();
        ui.frame(x, y, w, h, Ui.WELL, focused ? Ui.CYAN : hovered ? Ui.FAINT : Ui.LINE);
        if (value.isEmpty() && !focused) {
            ui.paragraph(hint, x + 4, y + 4, w - 8, Ui.FAINT);
            return;
        }
        top = Math.max(0, Math.min(top, lines.size() - rows()));
        for (int i = 0; i < rows() && top + i < lines.size(); i++) {
            int[] l = lines.get(top + i);
            ui.text(value.substring(l[0], l[1]), x + 4, y + 4 + i * 10, Ui.TEXT);
        }
        int line = lineOf(cursor);
        if (focused && line >= top && line < top + rows() && System.currentTimeMillis() / 500 % 2 == 0) {
            int cx = x + 4 + ui.c.textWidth(value.substring(lines.get(line)[0], Math.min(cursor, value.length())));
            int cy = y + 3 + (line - top) * 10;
            ui.c.fill(cx, cy, cx + 1, cy + 10, Ui.TEXT);
        }
        ScrollBar.draw(ui, x + w - 4, y + 2, h - 4, top, rows(), lines.size());
    }

    private void show() {
        if (measure == null) return;
        layout();
        int line = lineOf(cursor);
        if (line < top) top = line;
        if (line >= top + rows()) top = line - rows() + 1;
    }

    @Override
    public boolean press(double mx, double my, int button) {
        if (button != 0 || measure == null) return false;
        cursor = at(Math.min(lines.size() - 1, top + Math.max(0, (int) (my - y - 4) / 10)), mx - x - 4);
        return true;
    }

    private int at(int line, double px) {
        int[] l = lines.get(Math.max(0, line));
        int i = l[0];
        while (i < l[1] && measure.textWidth(value.substring(l[0], i + 1)) - 3 < px) i++;
        return i;
    }

    @Override
    public boolean scroll(double mx, double my, double amount) {
        int before = top;
        top = Math.max(0, Math.min(lines.size() - rows(), top - (int) Math.signum(amount) * 2));
        return top != before;
    }

    private void insert(String s) {
        StringBuilder clean = new StringBuilder();
        s.replace("\r\n", "\n").codePoints().filter(c -> c == '\n' || c >= 32 && c != 127 && c != 0xA7).forEach(clean::appendCodePoint);
        int room = max - value.length();
        if (clean.length() > room) clean.setLength(Math.max(0, room));
        value = value.substring(0, cursor) + clean + value.substring(cursor);
        cursor += clean.length();
        show();
    }

    @Override
    public boolean key(Key key, boolean shift, boolean ctrl) {
        if (measure == null) return false;
        int line = lineOf(cursor);
        int px = measure.textWidth(value.substring(lines.get(line)[0], cursor));
        switch (key) {
            case LEFT -> cursor = cursor == 0 ? 0 : value.offsetByCodePoints(cursor, -1);
            case RIGHT -> cursor = cursor == value.length() ? cursor : value.offsetByCodePoints(cursor, 1);
            case UP -> cursor = line == 0 ? 0 : at(line - 1, px);
            case DOWN -> cursor = line == lines.size() - 1 ? value.length() : at(line + 1, px);
            case HOME -> cursor = lines.get(line)[0];
            case END -> cursor = lines.get(line)[1];
            case ENTER -> insert("\n");
            case BACKSPACE -> {
                if (cursor == 0) return true;
                int from = value.offsetByCodePoints(cursor, -1);
                value = value.substring(0, from) + value.substring(cursor);
                cursor = from;
            }
            case DELETE -> {
                if (cursor < value.length()) value = value.substring(0, cursor) + value.substring(value.offsetByCodePoints(cursor, 1));
            }
            case V -> {
                if (!ctrl) return false;
                insert(clipboard.get().get());
            }
            case C -> {
                if (!ctrl) return false;
                clipboard.set().accept(value);
            }
            default -> {
                return false;
            }
        }
        show();
        return true;
    }

    @Override
    public boolean type(int codePoint) {
        insert(Character.toString(codePoint));
        return true;
    }
}
