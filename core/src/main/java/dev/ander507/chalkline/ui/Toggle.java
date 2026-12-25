package dev.ander507.chalkline.ui;

import java.util.function.Consumer;

/** A checkbox with its label. The state shows as a tick, not only as a colour. */
public final class Toggle extends Widget {
    private final String text;
    private final boolean on;
    private final Consumer<Boolean> change;

    public Toggle(int x, int y, int w, String text, boolean on, Consumer<Boolean> change) {
        super(x, y, w, 12);
        this.text = text;
        this.on = on;
        this.change = change;
        id = "toggle:" + text;
    }

    @Override
    public void render(Ui ui, boolean hovered, boolean focused) {
        ui.frame(x, y, 12, 12, on ? Ui.CYAN_DARK : hovered && enabled ? Ui.HOVER : Ui.WELL, on ? Ui.CYAN : Ui.LINE);
        if (on) {
            ui.c.fill(x + 3, y + 5, x + 5, y + 8, Ui.TEXT);
            ui.c.fill(x + 5, y + 6, x + 6, y + 9, Ui.TEXT);
            ui.c.fill(x + 6, y + 5, x + 7, y + 8, Ui.TEXT);
            ui.c.fill(x + 7, y + 4, x + 8, y + 7, Ui.TEXT);
            ui.c.fill(x + 8, y + 3, x + 9, y + 6, Ui.TEXT);
        }
        ui.text(text, x + 16, y + 2, w - 16, enabled ? Ui.SOFT : Ui.FAINT);
        if (focused) ui.focusRing(x, y, 12, 12);
    }

    @Override
    public boolean press(double mx, double my, int button) {
        if (button != 0 || !enabled) return false;
        change.accept(!on);
        return true;
    }

    @Override
    public boolean key(Key key, boolean shift, boolean ctrl) {
        return (key == Key.ENTER || key == Key.SPACE) && press(x, y, 0);
    }
}
