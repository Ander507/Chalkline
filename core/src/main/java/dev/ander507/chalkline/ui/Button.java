package dev.ander507.chalkline.ui;

/** Text, icon or both. */
public final class Button extends Widget {
    public enum Kind { NORMAL, PRIMARY, DANGER, GHOST }

    private final String text;
    private final String icon;
    private final Runnable action;
    private Kind kind = Kind.NORMAL;
    private boolean on;
    private int iconColor;

    public Button(int x, int y, int w, String icon, String text, Runnable action) {
        super(x, y, w, Ui.ROW);
        this.icon = icon;
        this.text = text;
        this.action = action;
    }

    public static Button icon(int x, int y, String icon, String tip, Runnable action) {
        Button b = new Button(x, y, Ui.ROW, icon, "", action);
        b.tip = tip;
        b.id = "icon:" + icon + ":" + tip;
        return b;
    }

    public Button kind(Kind k) {
        kind = k;
        return this;
    }

    /** Drawn as switched on. */
    public Button on(boolean v) {
        on = v;
        return this;
    }

    public Button iconColor(int argb) {
        iconColor = argb;
        return this;
    }

    @Override
    public void render(Ui ui, boolean hovered, boolean focused) {
        boolean hot = hovered && enabled;
        int fill = switch (kind) {
            case PRIMARY -> hot ? 0xFF1B7485 : Ui.CYAN_DARK;
            case DANGER -> hot ? 0xFF7F1D1D : Ui.RAISED;
            case NORMAL -> hot ? Ui.HOVER : Ui.RAISED;
            case GHOST -> hot ? Ui.HOVER : 0;
        };
        if (!enabled && kind != Kind.GHOST) fill = Ui.PANEL;
        if (on) fill = hot ? Ui.HOVER : Ui.RAISED;
        if (kind == Kind.GHOST) {
            if (fill != 0) ui.c.fill(x, y, x + w, y + h, fill);
        } else {
            ui.frame(x, y, w, h, fill, Ui.LINE);
            if (enabled) ui.c.fill(x + 1, y + 1, x + w - 1, y + 2, 0x14FFFFFF); // One light pixel on top, like Minecraft's own buttons
        }
        if (on) ui.c.fill(x, y + h - 1, x + w, y + h, Ui.CYAN);
        int color = !enabled ? Ui.FAINT : kind == Kind.DANGER ? (hot ? 0xFFFECACA : Ui.RED) : on || hot || kind == Kind.PRIMARY ? Ui.TEXT : Ui.SOFT;
        int tw = text.isEmpty() ? 0 : ui.c.textWidth(text);
        int content = (icon == null ? 0 : 12) + (icon != null && tw > 0 ? 3 : 0) + tw;
        int cx = x + Math.max(3, (w - content) / 2);
        if (icon != null) {
            ui.icon(icon, text.isEmpty() ? x + (w - 12) / 2 : cx, y + (h - 12) / 2, enabled && iconColor != 0 ? iconColor : color);
            cx += 15;
        }
        if (!text.isEmpty()) ui.text(text, cx, y + (h - 8) / 2, x + w - 3 - cx, color);
        if (focused) ui.focusRing(x, y, w, h);
    }

    @Override
    public boolean press(double mx, double my, int button) {
        if (button != 0 || !enabled) return false;
        action.run();
        return true;
    }

    @Override
    public boolean key(Key key, boolean shift, boolean ctrl) {
        if (key != Key.ENTER && key != Key.SPACE) return false;
        return press(x, y, 0);
    }

    /** Natural width for a text button. */
    public static int width(Canvas c, String icon, String text) {
        return c.textWidth(text) + (icon == null ? 12 : 25);
    }
}
