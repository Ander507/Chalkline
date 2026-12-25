package dev.ander507.chalkline.ui;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Picks one of a few values: click for the next, right click or the left arrow for the previous. */
public final class Cycle<T> extends Widget {
    private final List<T> values;
    private final T value;
    private final Function<T, String> name;
    private final Consumer<T> change;

    public Cycle(int x, int y, int w, List<T> values, T value, Function<T, String> name, Consumer<T> change) {
        super(x, y, w, Ui.ROW);
        this.values = values;
        this.value = value;
        this.name = name;
        this.change = change;
    }

    @Override
    public void render(Ui ui, boolean hovered, boolean focused) {
        boolean hot = hovered && enabled;
        ui.frame(x, y, w, h, hot ? Ui.HOVER : Ui.RAISED, Ui.LINE);
        int arrows = hot ? Ui.TEXT : Ui.FAINT;
        arrow(ui, x + 4, -1, arrows);
        arrow(ui, x + w - 7, 1, arrows);
        ui.centered(name.apply(value), x + w / 2, y + 4, w - 20, enabled ? Ui.SOFT : Ui.FAINT);
        if (focused) ui.focusRing(x, y, w, h);
    }

    private void arrow(Ui ui, int ax, int dir, int color) {
        for (int i = 0; i < 3; i++) {
            int px = dir < 0 ? ax + i : ax + 2 - i;
            ui.c.fill(px, y + 7 - i, px + 1, y + 9 + i, color);
        }
    }

    private boolean step(int d) {
        if (!enabled || values.isEmpty()) return false;
        change.accept(values.get(Math.floorMod(values.indexOf(value) + d, values.size())));
        return true;
    }

    @Override
    public boolean press(double mx, double my, int button) {
        if (button > 1) return false;
        return step(button == 1 || mx < x + 12 ? -1 : 1);
    }

    @Override
    public boolean key(Key key, boolean shift, boolean ctrl) {
        return switch (key) {
            case LEFT -> step(-1);
            case RIGHT, ENTER, SPACE -> step(1);
            default -> false;
        };
    }
}
