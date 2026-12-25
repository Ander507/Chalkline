package dev.ander507.chalkline.ui;

import java.util.function.Consumer;
import java.util.function.DoubleFunction;

public final class Slider extends Widget {
    private final double min, max, step;
    private double value;
    private final DoubleFunction<String> name;
    private final Consumer<Double> commit;
    private boolean dragging;

    /** @param commit called once when the value is final, not on every move */
    public Slider(int x, int y, int w, double min, double max, double step, double value, DoubleFunction<String> name, Consumer<Double> commit) {
        super(x, y, w, Ui.ROW);
        this.min = min;
        this.max = max;
        this.step = step;
        this.value = value;
        this.name = name;
        this.commit = commit;
    }

    @Override
    public void render(Ui ui, boolean hovered, boolean focused) {
        ui.frame(x, y, w, h, Ui.WELL, Ui.LINE);
        int at = x + 1 + (int) Math.round((value - min) / (max - min) * (w - 6));
        ui.c.fill(x + 1, y + 1, at, y + h - 1, enabled ? Ui.RAISED : Ui.PANEL);
        ui.c.fill(at, y + 1, at + 4, y + h - 1, !enabled ? Ui.FAINT : dragging || hovered ? Ui.TEXT : Ui.CYAN);
        ui.centered(name.apply(value), x + w / 2, y + 4, w - 8, enabled ? Ui.TEXT : Ui.FAINT);
        if (focused) ui.focusRing(x, y, w, h);
    }

    @Override
    public void adopt(Widget old) {
        if (old instanceof Slider s && s.dragging) {
            dragging = true;
            value = s.value;
        }
    }

    private void set(double v) {
        value = Math.max(min, Math.min(max, min + Math.round((v - min) / step) * step));
    }

    @Override
    public boolean press(double mx, double my, int button) {
        if (button != 0 || !enabled) return false;
        dragging = true;
        drag(mx, my);
        return true;
    }

    @Override
    public void drag(double mx, double my) {
        if (dragging) set(min + (mx - x - 3) / (w - 6) * (max - min));
    }

    @Override
    public void release() {
        if (!dragging) return;
        dragging = false;
        commit.accept(value);
    }

    @Override
    public boolean key(Key key, boolean shift, boolean ctrl) {
        int d = key == Key.LEFT ? -1 : key == Key.RIGHT ? 1 : 0;
        if (d == 0) return false;
        set(value + d * step * (shift ? 5 : 1));
        commit.accept(value);
        return true;
    }
}
