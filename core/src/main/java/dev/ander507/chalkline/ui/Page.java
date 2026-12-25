package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.geom.Colors;
import dev.ander507.chalkline.geom.Glyphs;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.PointShape;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.SymbolLook;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** One entry of the navigation column, with the pieces several pages share. */
abstract class Page extends Pane {
    static final List<Integer> EXPIRY_CHOICES = List.of(Expiry.SECONDS_NEVER, 5, 15, 30, 60, 300, 900, Expiry.SECONDS_DISCONNECT);

    private int navigation;
    /** On narrow windows the list and the details take turns. */
    private boolean details;

    Page(MenuView menu) {
        super(menu);
    }

    /** False for pages that work without a world. */
    boolean needsWorld() {
        return true;
    }

    protected Workspace ws() {
        return app.workspace();
    }

    /** The page itself, once it is known that a world is open if one is needed. */
    protected abstract void content();

    @Override
    protected final void build() {
        menu.navigation(this);
        if (!menu.blocked(this)) content();
    }

    void navigationEnds() {
        navigation = widgets.size();
    }

    @Override
    int firstOfPage() {
        return navigation;
    }

    // ---- Two columns ----

    protected boolean narrow() {
        return w < 300;
    }

    protected int listWidth() {
        return narrow() ? w : Math.max(140, w * 45 / 100);
    }

    protected boolean showList() {
        return !narrow() || !details;
    }

    protected void openDetails() {
        details = true;
    }

    /** Starts the details column, or returns null when only the list fits. */
    protected Form details(String scrollId) {
        if (narrow() && !details) return null;
        int dx = narrow() ? x : x + listWidth() + 6, dy = y;
        if (narrow()) {
            add(new Button(x, y, Button.width(ui.c, "UI_LEFT", t("back")), "UI_LEFT", t("back"), () -> {
                details = false;
                menu.changed();
            })).id("back");
            dy += Ui.ROW + 4;
        }
        int dw = x + w - dx;
        beginScroll(scrollId, dx, dy, dw, y + h - dy);
        return new Form(this, dx + 1, dy + 1, dw - 6);
    }

    // ---- Editing by id, so a late commit never writes back an outdated copy ----

    protected void marker(String key, UUID id, UnaryOperator<Marker> op) {
        Marker m = ws() == null ? null : ws().marker(id);
        if (m == null) return;
        if (ws().locked(m) && !key.equals("lock")) {
            app.say("chalkline.message.marker_locked");
            return;
        }
        Marker n = op.apply(m);
        if (!n.equals(m)) app.apply(Edit.update("chalkline.edit." + key, m, n));
    }

    protected void route(String key, UUID id, UnaryOperator<Route> op) {
        Route r = ws() == null ? null : ws().route(id);
        if (r == null) return;
        if (ws().locked(r) && !key.equals("lock")) {
            app.say("chalkline.message.marker_locked");
            return;
        }
        Route n = op.apply(r);
        if (!n.equals(r)) app.apply(Edit.update("chalkline.edit." + key, r, n));
    }

    // ---- Names ----

    static String key(Enum<?> e) {
        return e.name().toLowerCase(java.util.Locale.ROOT);
    }

    protected String expiryName(int seconds) {
        if (seconds == Expiry.SECONDS_NEVER) return t("expiry.never");
        if (seconds == Expiry.SECONDS_DISCONNECT) return t("expiry.disconnect");
        return duration(seconds);
    }

    protected String duration(long s) {
        if (s >= 3600) return s % 3600 == 0 ? t("time.hours", s / 3600) : t("time.hours_minutes", s / 3600, s % 3600 / 60);
        if (s >= 60) return s % 60 == 0 ? t("time.minutes", s / 60) : t("time.minutes_seconds", s / 60, s % 60);
        return t("time.seconds", s);
    }

    /** What a marker is called in lists: its label, or what it is. */
    protected String markerName(Marker m) {
        if (!m.label().isEmpty()) return m.label();
        if (m.type() == MarkerType.NUMBER) return app.tr(m.type().key()) + " " + m.number();
        if (m.type() == MarkerType.SYMBOL && m.style().symbol() != Symbol.NONE) return app.tr(m.style().symbol().key());
        return app.tr(m.type().key());
    }

    protected String place(int px, int py, int pz) {
        return app.settings().hideCoordinates.get() ? t("coordinates_hidden") : px + " " + py + " " + pz;
    }

    static String shortDimension(String id) {
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }

    /** The icon that stands for a marker: number, symbol, point shape or a plain square in its colour. */
    static void markerIcon(Ui ui, Marker m, int px, int py) {
        if (m.type() == MarkerType.NUMBER) ui.glyph(Glyphs.number(m.number()), px, py, 1, m.style().symbolColor() | 0xFF000000);
        else styleIcon(ui, m.type(), m.style(), px, py);
    }

    static void styleIcon(Ui ui, MarkerType type, Style s, int px, int py) {
        int line = s.lineColor() | 0xFF000000, symbol = s.symbolColor() | 0xFF000000;
        // Near-black marks would vanish on the dark list
        if (Colors.luminance(line) < 0.03f) ui.c.fill(px - 1, py - 1, px + 13, py + 13, 0xFF52525B);
        if (type == MarkerType.NUMBER) ui.icon("UI_HASH", px, py, symbol);
        else if (type == MarkerType.POINT) ui.icon("UI_TARGET", px, py, line);
        else if (s.symbol() != Symbol.NONE) ui.icon(s.symbol().name(), px, py, symbol);
        else if (s.outline().filled()) ui.c.fill(px + 1, py + 1, px + 11, py + 11, line);
        else ui.border(px + 1, py + 1, 10, 10, line);
    }

    // ---- Style controls, used for markers, presets and bulk edits ----

    protected void styleForm(Form f, String id, MarkerType type, Style s, Consumer<UnaryOperator<Style>> change) {
        boolean shape = type == MarkerType.BLOCK || type == MarkerType.FACE;
        f.color(id + ".color", t("style.color"), s.lineColor(), v -> change.accept(o -> o.withColor(v)));
        if (shape) {
            f.cycle(id + ".outline", t("style.outline"), List.of(Outline.values()), s.outline(), v -> app.tr(v.key()), v -> change.accept(o -> o.withOutline(v)));
        }
        if (type == MarkerType.POINT) {
            f.cycle(id + ".point", t("style.point"), List.of(PointShape.values()), s.point(), v -> app.tr(v.key()), v -> change.accept(o -> o.withPoint(v)));
            f.slider(id + ".size", t("style.size"), Style.MIN_POINT_SIZE, Style.MAX_POINT_SIZE, 0.05, s.pointSize(), v -> Math.round(v * 100) + "%",
                    v -> change.accept(o -> o.withPointSize(v.floatValue())));
        } else if (type != MarkerType.NUMBER) {
            f.choose(id + ".symbol", t("style.symbol"), s.symbol() == Symbol.NONE ? null : s.symbol().name(), app.tr(s.symbol().key()),
                    () -> menu.open(new SymbolPicker(menu, s.symbol(), v -> change.accept(o -> o.withSymbol(v)))));
        }
        if (shape) f.color(id + ".fill", t("style.fill"), s.fillColor(), v -> change.accept(o -> o.withFillColor(v)));
        if (type != MarkerType.POINT) f.color(id + ".symbolcolor", t("style.symbol_color"), s.symbolColor(), v -> change.accept(o -> o.withSymbolColor(v)));
        if (type != MarkerType.POINT) {
            SymbolLook look = s.look();
            f.cycle(id + ".place", t("style.place"), List.of(SymbolLook.Place.values()), look.place(), v -> app.tr(v.key()), v -> change.accept(o -> o.withLook(o.look().withPlace(v))));
            if (look.place() == SymbolLook.Place.CHOSEN) {
                for (Face side : Face.ALL) f.toggle(app.tr("chalkline.face." + key(side)), look.on(side, side), v -> change.accept(o -> o.withLook(o.look().withFace(side, v))));
            }
            f.cycle(id + ".badge", t("style.badge"), List.of(SymbolLook.Badge.values()), look.badge(), v -> app.tr(v.key()), v -> change.accept(o -> o.withLook(o.look().withBadge(v))));
            f.toggle(t("style.corner"), look.corner(), v -> change.accept(o -> o.withLook(o.look().withCorner(v))));
        }
        f.color(id + ".text", t("style.text_color"), s.textColor(), v -> change.accept(o -> o.withTextColor(v)));
        f.slider(id + ".labelsize", t("style.label_size"), Style.MIN_LABEL_SCALE, Style.MAX_LABEL_SCALE, 0.25, s.labelScale(), v -> Math.round(v * 100) + "%",
                v -> change.accept(o -> o.withLabel(v.floatValue(), o.labelBackground(), o.labelShadow())));
        f.toggle(t("style.label_background"), s.labelBackground(), v -> change.accept(o -> o.withLabel(o.labelScale(), v, o.labelShadow())));
        f.toggle(t("style.label_shadow"), s.labelShadow(), v -> change.accept(o -> o.withLabel(o.labelScale(), o.labelBackground(), v)));
    }

    /** Grid of all symbols. */
    static final class SymbolPicker extends Modal {
        private final Symbol now;
        private final Consumer<Symbol> done;

        SymbolPicker(MenuView menu, Symbol now, Consumer<Symbol> done) {
            super(menu, menu.app.tr("chalkline.ui.style.symbol"), 7 * 26 + 11, 24 + 5 * 26 + 4);
            this.now = now;
            this.done = done;
        }

        @Override
        protected void build() {
            Symbol[] all = Symbol.values();
            for (int i = 0; i < all.length; i++) {
                Symbol s = all[i];
                Button b = new Button(x + 7 + i % 7 * 26, y + 22 + i / 7 * 26, 23, s == Symbol.NONE ? "UI_CLOSE" : s.name(), "", () -> {
                    close();
                    done.accept(s);
                }).on(s == now);
                b.h = 23;
                b.tip = app.tr(s.key());
                b.id = "symbol" + i;
                add(b);
            }
        }
    }
}
