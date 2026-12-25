package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.geom.Colors;
import dev.ander507.chalkline.store.Palettes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

class ColorPicker extends Modal {
    private static final int MAX_FAVOURITES = 20;
    private static final int MAX_RECENT = 10;

    private final Consumer<Integer> done;
    private final int before;
    private float hue, sat, val;
    private int alpha;
    private boolean rgbMode = true;
    private int palette;

    ColorPicker(MenuView menu, String title, int argb, Consumer<Integer> done) {
        super(menu, title, 296, 214);
        this.done = done;
        before = argb;
        set(argb);
    }

    private void set(int argb) {
        float[] v = Colors.toHsv(argb);
        if (v[1] > 0 && v[2] > 0) hue = v[0]; // Greys have no hue of their own; keep the slider where it was
        if (v[2] > 0) sat = v[1];
        val = v[2];
        alpha = Colors.alpha(argb);
    }

    private int color() {
        return Colors.withAlpha(Colors.hsv(hue, sat, val), alpha);
    }

    @Override
    protected void build() {
        int lx = x + 6, top = y + 22, sq = 104;
        add(new Drag(lx, top, sq, sq, (u, px, py, pw, ph) -> {
            for (int i = 0; i < pw; i++) u.c.gradient(px + i, py, px + i + 1, py + ph, Colors.hsv(hue, i / (float) (pw - 1), 1), 0xFF000000);
            int cx = px + Math.round(sat * (pw - 1)), cy = py + Math.round((1 - val) * (ph - 1));
            u.border(cx - 3, cy - 3, 7, 7, 0xFF000000);
            u.border(cx - 2, cy - 2, 5, 5, 0xFFFFFFFF);
        }, (fx, fy) -> {
            sat = fx;
            val = 1 - fy;
        })).id("square");
        add(new Drag(lx + sq + 5, top, 10, sq, (u, px, py, pw, ph) -> {
            for (int i = 0; i < 6; i++) u.c.gradient(px, py + ph * i / 6, px + pw, py + ph * (i + 1) / 6, Colors.hsv(i / 6f, 1, 1), Colors.hsv((i + 1) % 6 / 6f, 1, 1));
            handle(u, px, py + Math.round(hue * (ph - 1)), pw);
        }, (fx, fy) -> hue = Math.min(0.9999f, fy))).id("hue");
        add(new Drag(lx + sq + 19, top, 10, sq, (u, px, py, pw, ph) -> {
            u.checker(px, py, pw, ph, 0);
            u.c.gradient(px, py, px + pw, py + ph, Colors.withAlpha(color(), 255), Colors.withAlpha(color(), 0));
            handle(u, px, py + Math.round((1 - alpha / 255f) * (ph - 1)), pw);
        }, (fx, fy) -> alpha = Math.round((1 - fy) * 255))).id("alpha").tip(t("color.alpha"));

        int rx = lx + sq + 35, rw = x + w - 6 - rx;
        add(new Custom(rx, top, rw, 16, (u, px, py, pw, ph) -> {
            u.swatch(px, py, pw / 2, ph, before);
            u.swatch(px + pw / 2, py, pw - pw / 2, ph, color());
        })).tip(t("color.compare"));
        label("HEX", rx, top + 23, 24, ui.muted());
        add(new Field(rx + 26, top + 19, rw - 26, "hex", Colors.toHex(color()), 9, clipboard())
                .filter(c -> c == '#' || Character.digit(c, 16) >= 0)
                .onCommit(s -> {
                    Integer v = Colors.parseHex(s);
                    if (v != null) set(v);
                    menu.changed();
                }));
        int half = (rw - 3) / 2;
        add(new Button(rx, top + 38, half, null, "RGB", () -> mode(true)).on(rgbMode)).id("rgb");
        add(new Button(rx + half + 3, top + 38, rw - half - 3, null, "HSV", () -> mode(false)).on(!rgbMode)).id("hsv");
        int sy = top + 57;
        int c = color();
        if (rgbMode) {
            slider(rx, sy, rw, "R", 255, c >> 16 & 255, v -> set(c & 0xFF00FFFF | v << 16));
            slider(rx, sy + 17, rw, "G", 255, c >> 8 & 255, v -> set(c & 0xFFFF00FF | v << 8));
            slider(rx, sy + 34, rw, "B", 255, c & 255, v -> set(c & 0xFFFFFF00 | v));
        } else {
            slider(rx, sy, rw, "H", 359, Math.round(hue * 360) % 360, v -> hue = v / 360f);
            slider(rx, sy + 17, rw, "S", 100, Math.round(sat * 100), v -> sat = v / 100f);
            slider(rx, sy + 34, rw, "V", 100, Math.round(val * 100), v -> val = v / 100f);
        }

        int py = top + sq + 6;
        List<Palettes.Palette> all = app.palettes().all();
        palette = Math.min(palette, all.size() + 1);
        List<Integer> pages = new ArrayList<>();
        for (int i = 0; i < all.size() + 2; i++) pages.add(i);
        IntFunction<String> name = i -> i == 0 ? t("color.favourites") : i == 1 ? t("color.recent") : PresetsPage.paletteName(app, all.get(i - 2));
        add(new Cycle<>(lx, py, 130, pages, palette, name::apply, v -> {
            palette = v;
            menu.changed();
        })).id("palette");
        boolean fav = favourites().contains(color());
        add(Button.icon(lx + 133, py, "UI_STAR", t(fav ? "color.unfavourite" : "color.favourite"), () -> favourite(!fav))
                .iconColor(fav ? 0xFFEAB308 : 0));
        List<Palettes.NamedColor> colors = new ArrayList<>();
        if (palette == 0) for (int v : favourites()) colors.add(new Palettes.NamedColor("", v));
        else if (palette == 1) for (int v : app.settings().recentColors) colors.add(new Palettes.NamedColor("", v));
        else colors.addAll(all.get(palette - 2).colors());
        if (colors.isEmpty()) label(t("color.empty"), lx, py + 24, w - 12, Ui.FAINT);
        int per = (w - 12) / 19;
        for (int i = 0; i < Math.min(colors.size(), per * 2); i++) {
            Palettes.NamedColor n = colors.get(i);
            String colorName = n.name().startsWith("@") ? app.tr(n.name().substring(1)) : n.name();
            add(new Swatch(lx + i % per * 19, py + 20 + i / per * 17, n.argb(), () -> {
                set(n.argb());
                menu.changed();
            })).id("swatch" + i).tip(colorName.isEmpty() ? Colors.toHex(n.argb()) : colorName + "  " + Colors.toHex(n.argb()));
        }
        footer(t("apply"), Button.Kind.PRIMARY, true, () -> {
            remember(color());
            picked(color());
        });
    }

    /** The apply button; picking the colour that was there already is not a change. */
    void picked(int argb) {
        if (argb != before) done.accept(argb);
    }

    private static void handle(Ui u, int px, int cy, int pw) {
        u.c.fill(px - 1, cy - 2, px + pw + 1, cy + 3, 0xFF000000);
        u.c.fill(px, cy - 1, px + pw, cy + 2, 0xFFFFFFFF);
    }

    private void mode(boolean rgb) {
        rgbMode = rgb;
        menu.changed();
    }

    private void slider(int sx, int sy, int sw, String name, int max, int value, IntConsumer set) {
        label(name, sx, sy + 4, 8, ui.muted());
        add(new Slider(sx + 11, sy, sw - 11, 0, max, 1, value, v -> Integer.toString((int) Math.round(v)), v -> {
            set.accept((int) Math.round(v));
            menu.changed();
        })).id("slider" + name);
    }

    private List<Integer> favourites() {
        return Arrays.stream(app.settings().favouriteColors).boxed().toList();
    }

    private void favourite(boolean add) {
        List<Integer> l = new ArrayList<>(favourites());
        l.remove((Integer) color());
        if (add) l.add(0, color());
        app.settings().favouriteColors = l.stream().limit(MAX_FAVOURITES).mapToInt(i -> i).toArray();
        menu.changed();
    }

    private void remember(int argb) {
        List<Integer> l = new ArrayList<>(Arrays.stream(app.settings().recentColors).boxed().toList());
        l.remove((Integer) argb);
        l.add(0, argb);
        app.settings().recentColors = l.stream().limit(MAX_RECENT).mapToInt(i -> i).toArray();
    }

    private interface Moved {
        void to(float fx, float fy);
    }

    /** An area where the mouse position is the value. */
    private final class Drag extends Widget {
        private final Custom.Painter painter;
        private final Moved moved;

        Drag(int x, int y, int w, int h, Custom.Painter painter, Moved moved) {
            super(x, y, w, h);
            this.painter = painter;
            this.moved = moved;
        }

        @Override
        public void render(Ui ui, boolean hovered, boolean focused) {
            painter.paint(ui, x, y, w, h);
            if (focused) ui.focusRing(x, y, w, h);
        }

        @Override
        public boolean press(double mx, double my, int button) {
            if (button != 0) return false;
            drag(mx, my);
            return true;
        }

        @Override
        public void drag(double mx, double my) {
            move((float) ((mx - x) / (w - 1)), (float) ((my - y) / (h - 1)));
        }

        private void move(float fx, float fy) {
            moved.to(Math.max(0, Math.min(1, fx)), Math.max(0, Math.min(1, fy)));
            menu.changed();
        }

        @Override
        public boolean key(Key key, boolean shift, boolean ctrl) {
            float step = shift ? 0.1f : 0.02f;
            boolean square = id.equals("square"), hueBar = id.equals("hue");
            float fx = square ? sat : 0, fy = square ? 1 - val : hueBar ? hue : 1 - alpha / 255f;
            switch (key) {
                case LEFT -> fx -= step;
                case RIGHT -> fx += step;
                case UP -> fy -= step;
                case DOWN -> fy += step;
                default -> {
                    return false;
                }
            }
            move(fx, fy);
            return true;
        }
    }

    private static final class Swatch extends Widget {
        private final int argb;
        private final Runnable pick;

        Swatch(int x, int y, int argb, Runnable pick) {
            super(x, y, 16, 14);
            this.argb = argb;
            this.pick = pick;
        }

        @Override
        public void render(Ui ui, boolean hovered, boolean focused) {
            ui.swatch(x, y, w, h, argb);
            if (hovered) ui.border(x, y, w, h, Ui.TEXT);
            if (focused) ui.focusRing(x, y, w, h);
        }

        @Override
        public boolean press(double mx, double my, int button) {
            if (button != 0) return false;
            pick.run();
            return true;
        }

        @Override
        public boolean key(Key key, boolean shift, boolean ctrl) {
            return (key == Key.ENTER || key == Key.SPACE) && press(x, y, 0);
        }
    }
}
