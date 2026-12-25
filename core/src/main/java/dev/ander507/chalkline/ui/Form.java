package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.geom.Colors;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import java.util.function.Function;

/** Stacks labelled controls from top to bottom. */
final class Form {
    private final Pane pane;
    final int x, w;
    int y;
    private final int labelWidth;

    Form(Pane pane, int x, int y, int w) {
        this.pane = pane;
        this.x = x;
        this.y = y;
        this.w = w;
        labelWidth = Math.min(90, w * 2 / 5);
    }

    void gap(int px) {
        y += px;
    }

    void heading(String s) {
        if (y > pane.y + 2) y += 4;
        pane.label(s, x, y, w, Ui.TEXT);
        int ly = y + 11;
        pane.add(new Custom(x, ly, w, 1, (u, px, py, pw, ph) -> u.c.fill(px, py, px + pw, py + 1, Ui.LINE)));
        y += 16;
    }

    void text(String s, int color) {
        y = pane.paragraph(s, x, y, w, color) + 3;
    }

    private int control(String label) {
        pane.label(label, x, y + 4, labelWidth - 4, pane.ui.muted());
        int cx = x + labelWidth;
        y += Ui.ROW + 3;
        return cx;
    }

    private int cw() {
        return w - labelWidth;
    }

    Field field(String id, String label, String value, int max, Consumer<String> commit) {
        int cx = control(label);
        return pane.add(new Field(cx, y - Ui.ROW - 3, cw(), id, value, max, pane.clipboard()).onCommit(commit));
    }

    /** A whole number; anything else typed is ignored and the old value returns. */
    Field number(String id, String label, int value, int min, int max, Consumer<Integer> commit) {
        return field(id, label, Integer.toString(value), 11, s -> {
            try {
                commit.accept(Math.max(min, Math.min(max, Integer.parseInt(s.trim()))));
            } catch (NumberFormatException e) {
                pane.menu.changed();
            }
        }).filter(c -> c >= '0' && c <= '9' || c == '-' && min < 0);
    }

    void area(String id, String hint, String value, int max, int height, Consumer<String> commit) {
        pane.add(new TextArea(x, y, w, height, id, value, max, pane.clipboard(), commit).hint(hint));
        y += height + 3;
    }

    <T> void cycle(String id, String label, List<T> values, T value, Function<T, String> name, Consumer<T> change) {
        int cx = control(label);
        pane.add(new Cycle<>(cx, y - Ui.ROW - 3, cw(), values, value, name, change)).id(id);
    }

    void slider(String id, String label, double min, double max, double step, double value, DoubleFunction<String> name, Consumer<Double> commit) {
        int cx = control(label);
        pane.add(new Slider(cx, y - Ui.ROW - 3, cw(), min, max, step, value, name, commit)).id(id);
    }

    void toggle(String label, boolean on, Consumer<Boolean> change) {
        pane.add(new Toggle(x, y + 2, w, label, on, change));
        y += Ui.ROW;
    }

    void color(String id, String label, int argb, Consumer<Integer> change) {
        int cx = control(label);
        pane.add(new ColorButton(cx, y - Ui.ROW - 3, cw(), argb, () -> pane.menu.open(new ColorPicker(pane.menu, label, argb, change)))).id(id);
    }

    /** A control that opens a chooser. */
    void choose(String id, String label, String icon, String value, Runnable open) {
        int cx = control(label);
        pane.add(new Button(cx, y - Ui.ROW - 3, cw(), icon, value, open)).id(id);
    }

    /** Buttons side by side, wrapping to the next line when they do not fit. */
    void buttons(Button... buttons) {
        int bx = x;
        for (Button b : buttons) {
            if (bx > x && bx + b.w > x + w) {
                bx = x;
                y += Ui.ROW + 3;
            }
            b.x = bx;
            b.y = y;
            b.w = Math.min(b.w, w);
            pane.add(b);
            bx += b.w + 3;
        }
        y += Ui.ROW + 3;
    }

    Button button(String icon, String text, Runnable action) {
        return new Button(0, 0, Button.width(pane.ui.c, icon, text), icon, text, action).id("button:" + text);
    }

    /** Shows a colour with its hex code. */
    static final class ColorButton extends Widget {
        private final int argb;
        private final Runnable open;

        ColorButton(int x, int y, int w, int argb, Runnable open) {
            super(x, y, w, Ui.ROW);
            this.argb = argb;
            this.open = open;
        }

        @Override
        public void render(Ui ui, boolean hovered, boolean focused) {
            ui.frame(x, y, w, h, hovered && enabled ? Ui.HOVER : Ui.RAISED, Ui.LINE);
            ui.swatch(x + 3, y + 3, 18, 10, argb);
            ui.text(Colors.toHex(argb), x + 25, y + 4, w - 28, enabled ? Ui.SOFT : Ui.FAINT);
            if (focused) ui.focusRing(x, y, w, h);
        }

        @Override
        public boolean press(double mx, double my, int button) {
            if (button != 0 || !enabled) return false;
            open.run();
            return true;
        }

        @Override
        public boolean key(Key key, boolean shift, boolean ctrl) {
            return (key == Key.ENTER || key == Key.SPACE) && press(x, y, 0);
        }
    }
}
