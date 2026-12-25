package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Chalkline;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A set of widgets with one keyboard focus: a page of the menu or a dialog on top of it. */
abstract class Pane {
    protected final MenuView menu;
    protected final Chalkline app;
    protected int x, y, w, h;
    /** For measuring text while building. */
    protected Ui ui;
    final List<Widget> widgets = new ArrayList<>();
    final List<Area> areas = new ArrayList<>();
    private Area current;
    Widget focus;
    private Widget pressed;
    private boolean keyboard;

    Pane(MenuView menu) {
        this.menu = menu;
        app = menu.app;
    }

    /** Adds the widgets for the current data. Called again whenever something changed. */
    protected abstract void build();

    /** Delete was pressed outside a text field. */
    protected void deletePressed() { }

    protected void closed() { }

    protected String t(String key, Object... args) {
        return app.tr("chalkline.ui." + key, args);
    }

    protected <T extends Widget> T add(T widget) {
        widgets.add(widget);
        if (current != null) current.add(widget);
        return widget;
    }

    protected void label(String s, int lx, int ly, int lw, int color) {
        add(new Custom(lx, ly, lw, 9, (u, px, py, pw, ph) -> u.text(s, px, py, pw, color)));
    }

    /** Adds wrapped text and returns the y below it. */
    protected int paragraph(String s, int lx, int ly, int lw, int color) {
        List<String> lines = Ui.wrap(ui.c, s, lw);
        add(new Custom(lx, ly, lw, lines.size() * 10, (u, px, py, pw, ph) -> {
            for (int i = 0; i < lines.size(); i++) u.text(lines.get(i), px, py + i * 10, color);
        }));
        return ly + lines.size() * 10;
    }

    /** Everything added until {@link #endScroll} scrolls inside this rectangle. */
    protected void beginScroll(String id, int ax, int ay, int aw, int ah) {
        current = new Area(id, ax, ay, aw, ah);
        areas.add(current);
    }

    protected void endScroll() {
        current = null;
    }

    protected Field.Clipboard clipboard() {
        return new Field.Clipboard(app.platform()::clipboard, app.platform()::setClipboard);
    }

    final void layout(Ui measure, int nx, int ny, int nw, int nh) {
        ui = measure;
        x = nx;
        y = ny;
        w = nw;
        h = nh;
        Map<String, Widget> old = new HashMap<>();
        for (Widget o : widgets) if (!o.id.isEmpty()) old.put(o.id, o);
        Map<String, Area> oldAreas = new HashMap<>();
        for (Area a : areas) oldAreas.put(a.id, a);
        Widget oldFocus = focus, oldPressed = pressed;
        widgets.clear();
        areas.clear();
        current = null;
        focus = pressed = null;
        build();
        current = null;
        for (Area a : areas) {
            Area o = oldAreas.get(a.id);
            a.scrollTo(o == null ? 0 : o.scroll);
        }
        for (int i = 0; i < widgets.size(); i++) {
            Widget n = widgets.get(i);
            Widget o = n.id.isEmpty() ? null : old.get(n.id);
            if (o == null || o.getClass() != n.getClass()) continue;
            if (o == oldFocus && o.dirty()) { // Someone is typing: keep the very same field
                o.x = n.x;
                o.y = n.y;
                o.w = n.w;
                o.h = n.h;
                o.baseY = n.baseY;
                o.area = n.area;
                if (n.area != null) n.area.children.set(n.area.children.indexOf(n), o);
                widgets.set(i, o);
                n = o;
            } else {
                n.adopt(o);
            }
            if (o == oldFocus) focus = n;
            if (o == oldPressed) pressed = n;
        }
        if (oldFocus != null && focus == null) oldFocus.blur();
    }

    void setFocus(Widget target, boolean byKeyboard) {
        keyboard = byKeyboard;
        if (focus == target) return;
        Widget old = focus;
        focus = target;
        if (old != null) old.blur();
        if (target != null && target.area != null) target.area.reveal(target);
    }

    void focusId(String id) {
        for (Widget o : widgets) if (o.id.equals(id)) setFocus(o, true);
    }

    private Widget at(double mx, double my) {
        for (int i = widgets.size() - 1; i >= 0; i--) {
            Widget o = widgets.get(i);
            if (o.contains(mx, my) && (o.area == null || o.area.contains(mx, my)) && !(o instanceof Custom && o.tip.isEmpty())) return o;
        }
        return null;
    }

    void render(Ui u, boolean top) {
        Widget hover = top && pressed == null ? at(u.mouseX, u.mouseY) : pressed;
        for (Widget o : widgets) {
            Area a = o.area;
            if (a != null && (o.y + o.h < a.y || o.y > a.y + a.h)) continue;
            if (a != null) u.c.pushClip(a.x, a.y, a.x + a.w, a.y + a.h);
            o.render(u, o == hover, o == focus && (keyboard || o.textInput()));
            if (a != null) u.c.popClip();
        }
        for (Area a : areas) ScrollBar.draw(u, a.x + a.w - 2, a.y, a.h, a.scroll, a.h, a.content);
    }

    String tipAt(double mx, double my) {
        Widget o = pressed == null ? at(mx, my) : null;
        return o == null ? "" : o.tipAt(mx, my);
    }

    void press(double mx, double my, int button) {
        Widget o = at(mx, my);
        if (focus != null && focus != o) {
            setFocus(null, false);
            if (menu.refresh()) o = at(mx, my); // Leaving a field saved it; what was under the mouse is now rebuilt
        }
        if (o == null) return;
        if (o.focusable()) setFocus(o, false);
        pressed = o;
        if (o.press(mx, my, button) && (o instanceof Button || o instanceof Toggle || o instanceof Cycle<?>)) app.sound(dev.ander507.chalkline.app.Platform.Sound.CLICK);
    }

    void drag(double mx, double my) {
        if (pressed != null) pressed.drag(mx, my);
    }

    void release() {
        Widget o = pressed;
        pressed = null;
        if (o != null) o.release();
    }

    void scroll(double mx, double my, double amount) {
        Widget o = at(mx, my);
        if (o != null && o.scroll(mx, my, amount)) return;
        for (Area a : areas) if (a.contains(mx, my)) a.scrollBy(-amount * 20);
    }

    boolean key(Key key, boolean shift, boolean ctrl) {
        if (focus != null && focus.key(key, shift, ctrl)) return true;
        boolean typing = focus != null && focus.textInput();
        switch (key) {
            case TAB -> move(shift ? -1 : 1);
            case UP -> move(-1);
            case DOWN -> move(1);
            case DELETE -> {
                if (!typing) deletePressed();
            }
            case F -> {
                if (!ctrl) return false;
                focusId("search");
            }
            case Z, Y -> {
                if (!ctrl || typing || app.workspace() == null) return false;
                if (key == Key.Y || shift) app.redo();
                else app.undo();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void move(int d) {
        int n = widgets.size(), i = widgets.indexOf(focus);
        if (i < 0) i = d > 0 ? firstOfPage() - 1 : n;
        for (int k = 0; k < n; k++) {
            i = Math.floorMod(i + d, n);
            if (widgets.get(i).focusable()) {
                setFocus(widgets.get(i), true);
                return;
            }
        }
    }

    /** Index of the first widget that is not part of the navigation column. */
    int firstOfPage() {
        return 0;
    }

    void type(int codePoint) {
        if (focus != null) focus.type(codePoint);
    }

    void leave() {
        setFocus(null, false);
        closed();
    }
}
