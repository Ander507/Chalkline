package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Chalkline;
import dev.ander507.chalkline.app.Platform;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.store.WorkspaceStore;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** The main menu: a navigation column, one page, and dialogs on top. */
public final class MenuView implements View {
    private static final int MAX_W = 560, MAX_H = 340, TITLE = 18;
    private static int lastPage;

    final Chalkline app;
    Ui ui;
    private final List<Page> pages = new ArrayList<>();
    private final Deque<Modal> modals = new ArrayDeque<>();
    private int page;
    private Canvas canvas;
    private int width, height;
    private float scale = 1;
    private int px, py, pw, ph, nav;
    private boolean wide;
    private boolean changed;
    private int revision = -1;
    private double mouseX, mouseY;
    private long tipSince;
    private String tip = "";
    private String message = "";
    private long messageUntil;
    /** Runs once there is something to measure text with. */
    private Runnable opening;

    public MenuView(Chalkline app) {
        this.app = app;
        pages.add(new HomePage(this));
        pages.add(new MarkersPage(this));
        pages.add(new WaypointsPage(this));
        pages.add(new ProfilesPage(this));
        pages.add(new RoutesPage(this));
        pages.add(new SequencesPage(this));
        pages.add(new PresetsPage(this));
        pages.add(new NotesPage(this));
        pages.add(new PracticePage(this));
        pages.add(new TransferPage(this));
        pages.add(new SettingsPage(this));
        pages.add(new HelpPage(this));
        pages.add(new AboutPage(this));
        page = lastPage;
    }

    /** Opens the marker page with this marker selected. */
    public static MenuView editing(Chalkline app, Marker m) {
        MenuView v = new MenuView(app);
        v.page = 1;
        ((MarkersPage) v.pages.get(1)).select(m);
        return v;
    }

    public static MenuView waypoints(Chalkline app) {
        MenuView v = new MenuView(app);
        v.page = 2;
        return v;
    }

    /** Asks for the name of a new waypoint, at the targeted block if there is one and else at the player. */
    public static MenuView newWaypoint(Chalkline app, dev.ander507.chalkline.app.Hit target) {
        MenuView v = waypoints(app);
        v.opening = () -> v.page(WaypointsPage.class).create(target);
        return v;
    }

    public static MenuView deletingWaypoint(Chalkline app, dev.ander507.chalkline.model.Waypoint w) {
        MenuView v = waypoints(app);
        v.opening = () -> v.page(WaypointsPage.class).confirmDelete(w);
        return v;
    }

    private static final String[] NAMES = {"home", "markers", "waypoints", "profiles", "routes", "sequences", "presets", "notes", "practice", "transfer", "settings", "help", "about"};

    private static String icon(int i) {
        return i == 0 ? "UI_EDIT" : "UI_" + NAMES[i].toUpperCase(java.util.Locale.ROOT);
    }

    // ---- For panes ----

    /** Something the interface shows has changed; widgets are rebuilt before the next event or frame. */
    void changed() {
        changed = true;
    }

    void open(Modal m) {
        modals.push(m);
        changed = true;
    }

    void close(Modal m) {
        if (modals.remove(m)) m.leave();
        changed = true;
    }

    void go(String name) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) show(i);
    }

    @SuppressWarnings("unchecked")
    <T extends Page> T page(Class<T> type) {
        for (Page p : pages) if (type.isInstance(p)) return (T) p;
        throw new IllegalArgumentException(type.getName());
    }

    private void show(int i) {
        if (i == page) return;
        pages.get(page).leave();
        page = lastPage = i;
        changed = true;
    }

    /** Confirms first when the user asked for that and enough is at stake. */
    void confirmDelete(int count, String title, String text, Runnable run) {
        if (app.settings().confirmBulkDelete.get() && count >= app.settings().bulkDeleteThreshold.get()) {
            open(new Modal.Confirm(this, title, text, app.tr("chalkline.ui.delete"), true, run));
        } else {
            run.run();
        }
    }

    /** Short feedback in the title bar. */
    void notice(String s) {
        message = s;
        messageUntil = System.currentTimeMillis() + 4000;
    }

    private Pane top() {
        return modals.isEmpty() ? pages.get(page) : modals.peek();
    }

    /** Rebuilds the widgets if needed. Returns true if it did. */
    boolean refresh() {
        int now = app.workspace() == null ? -1 : app.workspace().revision();
        if (now != revision) changed = true;
        if (!changed || ui == null) return false;
        changed = false;
        revision = now;
        layout();
        return true;
    }

    private void layout() {
        Page p = pages.get(page);
        p.layout(ui, px + nav + 6, py + TITLE + 5, pw - nav - 12, ph - TITLE - 11);
        for (Modal m : modals) {
            int mw = Math.min(m.wantW, width - 8), mh = Math.min(m.wantH, height - 8);
            m.layout(ui, (width - mw) / 2, (height - mh) / 2, mw, mh);
        }
    }

    /** Called by pages first, so Tab reaches the navigation like everything else. */
    void navigation(Page p) {
        int rows = pages.size(), step = Math.min(20, (ph - TITLE - 6) / rows);
        for (int i = 0; i < rows; i++) {
            int index = i;
            p.add(new NavButton(px + 1, py + TITLE + 3 + i * step, nav - 1, step, icon(i), wide ? app.tr("chalkline.ui.nav." + NAMES[i]) : "", i == page, () -> show(index)))
                    .id("nav" + i).tip(wide ? "" : app.tr("chalkline.ui.nav." + NAMES[i]));
        }
        p.navigationEnds();
    }

    /** What to show instead of a page that needs a world. Returns true if it took over. */
    boolean blocked(Page p) {
        if (app.workspace() != null || !p.needsWorld()) return false;
        int cx = p.x + 4, cw = Math.min(300, p.w - 8);
        WorkspaceStore.LoadResult broken = app.problem();
        if (broken == null) {
            p.label(app.tr("chalkline.ui.no_world.title"), cx, p.y + 6, cw, Ui.TEXT);
            p.paragraph(app.tr("chalkline.ui.no_world.text"), cx, p.y + 20, cw, ui.muted());
            return true;
        }
        p.label(app.tr("chalkline.ui.broken.title"), cx, p.y + 6, cw, Ui.RED);
        boolean newer = broken.status() == WorkspaceStore.Status.TOO_NEW;
        int y = p.paragraph(app.tr(newer ? "chalkline.ui.broken.newer" : "chalkline.ui.broken.text"), cx, p.y + 20, cw, ui.muted()) + 6;
        List<Path> backups = broken.backups();
        for (int i = 0; i < Math.min(4, backups.size()); i++) {
            Path b = backups.get(i);
            p.add(new Button(cx, y, cw, "UI_CLOCK", app.tr("chalkline.ui.broken.restore", backupName(b)), () -> {
                app.resolveProblem(b);
                changed = true;
            })).id("backup" + i);
            y += Ui.ROW + 3;
        }
        p.add(new Button(cx, y, cw, "UI_PLUS", app.tr("chalkline.ui.broken.fresh"), () -> open(new Modal.Confirm(this, app.tr("chalkline.ui.broken.fresh"),
                app.tr("chalkline.ui.broken.fresh_text"), app.tr("chalkline.ui.broken.fresh"), true, () -> {
            app.resolveProblem(null);
            changed = true;
        })))).id("fresh");
        return true;
    }

    static String backupName(Path p) {
        String s = p.getFileName().toString();
        try {
            return java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.MEDIUM, java.time.format.FormatStyle.SHORT)
                    .withZone(java.time.ZoneId.systemDefault()).format(java.nio.file.Files.getLastModifiedTime(p).toInstant());
        } catch (java.io.IOException e) {
            return s;
        }
    }

    // ---- View ----

    @Override
    public String title() {
        return "Chalkline";
    }

    @Override
    public void resize(Canvas measure, int screenW, int screenH) {
        canvas = measure;
        // Change the size in whole screen pixels only, so text stays sharp
        int g = Math.max(1, measure.guiScale());
        int want = g + app.settings().interfaceSize.get().ordinal() - 1;
        while (want > g && (screenW * g / want < 320 || screenH * g / want < 240)) want--;
        scale = Math.max(1, want) / (float) g;
        width = (int) (screenW / scale);
        height = (int) (screenH / scale);
        ui = new Ui(measure, app.settings().highContrast.get());
        pw = Math.min(MAX_W, width - 8);
        ph = Math.min(MAX_H, height - 8);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        wide = pw >= 410;
        nav = wide ? 88 : 20;
        if (opening != null) {
            Runnable run = opening;
            opening = null;
            run.run();
        }
        changed = true;
        refresh();
    }

    /** After a setting that affects size or colours. */
    void restyle() {
        if (canvas != null) resize(canvas, Math.round(width * scale), Math.round(height * scale));
    }

    @Override
    public void render(Canvas c, int mx, int my) {
        canvas = c;
        mouseX = mx / scale;
        mouseY = my / scale;
        if (ui.c != c) ui = new Ui(c, app.settings().highContrast.get());
        ui.mouseX = (int) mouseX;
        ui.mouseY = (int) mouseY;
        refresh();
        c.pushTransform(0, 0, scale);
        c.fill(px + 2, py + 2, px + pw + 2, py + ph + 2, 0x60000000);
        ui.frame(px, py, pw, ph, Ui.PANEL, Ui.LINE);
        c.fill(px + 1, py + 1, px + pw - 1, py + TITLE, Ui.WELL);
        c.fill(px + 1, py + TITLE, px + pw - 1, py + TITLE + 1, Ui.LINE);
        c.fill(px + nav, py + TITLE + 1, px + nav + 1, py + ph - 1, Ui.LINE);
        logo(px + 5, py + 3);
        ui.text("Chalkline", px + 21, py + 5, Ui.TEXT);
        String right = System.currentTimeMillis() < messageUntil ? message : app.containerName();
        String error = app.store().lastError();
        if (error != null) right = app.tr("chalkline.ui.save_failed");
        int room = pw - 90;
        String fitted = Ui.fit(c, right, room);
        ui.text(fitted, px + pw - 6 - c.textWidth(fitted), py + 5, error != null ? Ui.RED : System.currentTimeMillis() < messageUntil ? Ui.CYAN : ui.muted());
        pages.get(page).render(ui, modals.isEmpty());
        for (java.util.Iterator<Modal> it = modals.descendingIterator(); it.hasNext(); ) {
            Modal m = it.next();
            c.nextLayer();
            c.fill(px, py, px + pw, py + ph, 0x90000000);
            ui.frame(m.x, m.y, m.w, m.h, Ui.PANEL, Ui.FAINT);
            c.fill(m.x + 1, m.y + 1, m.x + m.w - 1, m.y + 17, Ui.WELL);
            ui.text(m.title, m.x + 6, m.y + 5, m.w - 12, Ui.TEXT);
            m.render(ui, m == modals.peek());
        }
        tooltip(c);
        c.popTransform();
    }

    private void tooltip(Canvas c) {
        String now = app.settings().tooltips.get() ? top().tipAt(mouseX, mouseY) : "";
        if (!now.equals(tip)) {
            tip = now;
            tipSince = System.currentTimeMillis();
        }
        if (tip.isEmpty() || System.currentTimeMillis() - tipSince < 350) return;
        c.nextLayer();
        List<String> lines = Ui.wrap(c, tip, Math.min(180, width - 20));
        int tw = 0;
        for (String l : lines) tw = Math.max(tw, c.textWidth(l));
        int tx = (int) Math.min(mouseX + 9, width - tw - 10), ty = (int) mouseY + 12;
        if (ty + lines.size() * 10 + 8 > height) ty = (int) mouseY - lines.size() * 10 - 8;
        ui.frame(tx, ty, tw + 8, lines.size() * 10 + 5, Ui.WELL, Ui.FAINT);
        for (int i = 0; i < lines.size(); i++) ui.text(lines.get(i), tx + 4, ty + 4 + i * 10, Ui.SOFT);
    }

    /** The brand mark at 12 pixels: a chalked cube corner with a cyan stroke. */
    private void logo(int lx, int ly) {
        Canvas c = ui.c;
        c.fill(lx + 1, ly + 1, lx + 5, ly + 3, Ui.TEXT);
        c.fill(lx + 1, ly + 3, lx + 3, ly + 5, Ui.TEXT);
        c.fill(lx + 7, ly + 1, lx + 11, ly + 3, Ui.TEXT);
        c.fill(lx + 9, ly + 3, lx + 11, ly + 5, Ui.TEXT);
        c.fill(lx + 1, ly + 7, lx + 3, ly + 11, Ui.TEXT);
        c.fill(lx + 3, ly + 9, lx + 5, ly + 11, Ui.TEXT);
        c.fill(lx + 7, ly + 9, lx + 11, ly + 11, Ui.CYAN);
        c.fill(lx + 9, ly + 7, lx + 11, ly + 9, Ui.CYAN);
    }

    @Override
    public boolean mouseDown(double mx, double my, int button) {
        refresh();
        double x = mx / scale, y = my / scale;
        Pane t = top();
        if (t instanceof Modal m && !(x >= m.x && y >= m.y && x < m.x + m.w && y < m.y + m.h)) {
            close(m);
        } else {
            t.press(x, y, button);
        }
        refresh();
        return true;
    }

    @Override
    public void mouseUp(double mx, double my, int button) {
        top().release();
        refresh();
    }

    @Override
    public void mouseDrag(double mx, double my, int button) {
        top().drag(mx / scale, my / scale);
        refresh();
    }

    @Override
    public void scroll(double mx, double my, double amount) {
        top().scroll(mx / scale, my / scale, amount);
        refresh();
    }

    @Override
    public boolean keyDown(Key key, boolean shift, boolean ctrl, boolean alt) {
        refresh();
        boolean used;
        if (key == Key.ESCAPE) {
            used = !modals.isEmpty();
            if (used) close(modals.peek());
        } else if (ctrl && (key == Key.PAGE_UP || key == Key.PAGE_DOWN) && modals.isEmpty()) {
            show(Math.floorMod(page + (key == Key.PAGE_UP ? -1 : 1), pages.size()));
            used = true;
        } else {
            used = top().key(key, shift, ctrl);
        }
        refresh();
        return used;
    }

    /** True while letters go into a text field, so the menu key types instead of closing the menu. */
    public boolean typing() {
        return top().focus != null && top().focus.textInput();
    }

    @Override
    public void charTyped(int codePoint) {
        top().type(codePoint);
        refresh();
    }

    @Override
    public void closed() {
        while (!modals.isEmpty()) modals.pop().leave();
        pages.get(page).leave();
        app.settings().save();
    }

    Platform platform() {
        return app.platform();
    }

    private static final class NavButton extends Widget {
        private final String icon, text;
        private final boolean on;
        private final Runnable action;

        NavButton(int x, int y, int w, int h, String icon, String text, boolean on, Runnable action) {
            super(x, y, w, h);
            this.icon = icon;
            this.text = text;
            this.on = on;
            this.action = action;
        }

        @Override
        public void render(Ui ui, boolean hovered, boolean focused) {
            if (on || hovered) ui.c.fill(x, y, x + w, y + h, on ? Ui.RAISED : 0xFF1F1F23);
            if (on) ui.c.fill(x, y, x + 2, y + h, Ui.CYAN);
            int color = on ? Ui.TEXT : hovered ? Ui.SOFT : ui.muted();
            ui.icon(icon, x + 5, y + (h - 12) / 2, color);
            ui.text(text, x + 21, y + (h - 8) / 2, w - 23, color);
            if (focused) ui.border(x, y, w, h, Ui.CYAN);
        }

        @Override
        public boolean press(double mx, double my, int button) {
            if (button != 0) return false;
            action.run();
            return true;
        }

        @Override
        public boolean key(Key key, boolean shift, boolean ctrl) {
            return (key == Key.ENTER || key == Key.SPACE) && press(x, y, 0);
        }
    }
}
