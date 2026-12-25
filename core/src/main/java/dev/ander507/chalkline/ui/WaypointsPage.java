package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Hit;
import dev.ander507.chalkline.app.Marking;
import dev.ander507.chalkline.app.Waypoints;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.geom.WaypointLayer;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.Text;
import dev.ander507.chalkline.model.Waypoint;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** The waypoint manager and editor. Coordinates and distances can always be looked up here, whatever is shown in the world. */
final class WaypointsPage extends Page {
    private enum Scope { HERE, ALL, SHOWN, HIDDEN, TEMPORARY, PROFILE }

    private enum Sort { NEAREST, NAME, NEWEST, OLDEST }

    private final Set<UUID> selected = new LinkedHashSet<>();
    private String search = "";
    private Scope scope = Scope.ALL;
    private Sort sort = Sort.NEAREST;
    /** Null shows every folder or category; an empty folder is "no folder". */
    private String folder;
    private Waypoint.Category category;
    private List<Waypoint> shown = List.of();
    private UUID reveal;

    WaypointsPage(MenuView menu) {
        super(menu);
        Waypoint w = menu.app.waypoints().selected();
        if (w != null) selected.add(w.id());
    }

    void select(Waypoint w) {
        selected.clear();
        selected.add(w.id());
        app.waypoints().select(w);
        reveal = w.id();
        search = "";
        folder = null;
        category = null;
        scope = Scope.ALL;
        openDetails();
        menu.changed();
    }

    private List<Waypoint> filtered(Hit me) {
        String q = search.trim().toLowerCase(Locale.ROOT);
        UUID active = ws().activeProfile() == null ? null : ws().activeProfile().id();
        List<Waypoint> out = new ArrayList<>();
        for (Waypoint w : ws().waypoints()) {
            boolean in = switch (scope) {
                case HERE -> me != null && w.dimension().equals(me.dimension());
                case ALL -> true;
                case SHOWN -> ws().shown(w);
                case HIDDEN -> !ws().shown(w);
                case TEMPORARY -> w.expiry().temporary();
                case PROFILE -> active != null && active.equals(w.profileId());
            };
            if (in && (folder == null || folder.equals(w.folder())) && (category == null || category == w.category()) && (q.isEmpty() || matches(w, q))) out.add(w);
        }
        Comparator<Waypoint> name = Comparator.comparing(w -> w.name().toLowerCase(Locale.ROOT));
        out.sort(switch (sort) {
            case NEAREST -> Comparator.comparingDouble((Waypoint w) -> Waypoints.distance(w, me)).thenComparing(name);
            case NAME -> name;
            case NEWEST -> Comparator.comparingLong(Waypoint::created).reversed();
            case OLDEST -> Comparator.comparingLong(Waypoint::created);
        });
        return out;
    }

    private boolean matches(Waypoint w, String q) {
        return (w.name() + "\n" + w.description() + "\n" + w.folder() + "\n" + app.tr(w.category().key())).toLowerCase(Locale.ROOT).contains(q)
                || !app.settings().hideCoordinates.get() && (w.x() + " " + w.y() + " " + w.z()).contains(q);
    }

    @Override
    protected void content() {
        if (!app.settings().waypoints.get()) {
            int end = paragraph(t("waypoints.off"), x + 2, y + 2, Math.min(w - 4, 320), Ui.SOFT) + 6;
            String s = t("waypoints.turn_on");
            add(new Button(x + 2, end, Button.width(ui.c, null, s), null, s, () -> {
                app.settings().waypoints.set(true);
                app.settingsChanged();
                menu.changed();
            })).id("turnon");
            return;
        }
        selected.removeIf(id -> ws().waypoint(id) == null);
        shown = filtered(app.platform().playerPosition());
        if (showList()) list();
        Form f = details("waypoint" + (selected.size() == 1 ? selected.iterator().next() : ""));
        if (f == null) return;
        if (selected.isEmpty()) f.text(t("waypoints.pick"), Ui.FAINT);
        else if (selected.size() == 1) one(f, ws().waypoint(selected.iterator().next()));
        else many(f);
        endScroll();
    }

    // ---- List ----

    private void list() {
        int lw = listWidth(), half = (lw - 3) / 2;
        add(new Field(x, y, lw, "search", search, 64, clipboard()).hint(t("waypoints.search")).onChange(s -> {
            search = s;
            menu.changed();
        }));
        add(new Cycle<>(x, y + 19, half, List.of(Scope.values()), scope, v -> t("waypoints.scope." + key(v)), v -> flip(() -> scope = v))).id("scope");
        add(new Cycle<>(x + half + 3, y + 19, lw - half - 3, List.of(Sort.values()), sort, v -> t("waypoints.sort." + key(v)), v -> flip(() -> sort = v))).id("sort");
        String all = t("waypoints.all_folders");
        add(new Button(x, y + 38, half, "UI_PROFILES", folder == null ? all : folder.isEmpty() ? t("waypoints.no_folder") : folder, () -> {
            List<String> choices = new ArrayList<>(List.of(all, t("waypoints.no_folder")));
            choices.addAll(app.waypoints().folders());
            choose(t("waypoints.folder"), choices, v -> flip(() -> folder = v == all ? null : v == choices.get(1) ? "" : v));
        }).on(folder != null)).id("folder");
        List<Waypoint.Category> kinds = new ArrayList<>();
        kinds.add(null);
        kinds.addAll(List.of(Waypoint.Category.values()));
        add(new Cycle<>(x + half + 3, y + 38, lw - half - 3, kinds, category, v -> v == null ? t("waypoints.all_categories") : app.tr(v.key()), v -> flip(() -> category = v))).id("category");

        int ly = y + 57;
        Hit me = app.platform().playerPosition();
        ListBox<Waypoint> box = new ListBox<>(x, ly, lw, y + h - ly - 19, "waypoints", shown, 22, (u, w, rx, ry, rw, hovered) -> row(u, w, me, rx, ry, rw, hovered));
        box.empty(t(ws().waypoints().isEmpty() ? "waypoints.none" : "no_match"));
        box.selected(w -> selected.contains(w.id())).onClick(c -> {
            Waypoint w = c.item();
            boolean check = c.fromRight() > lw - 24 && c.fromRight() < lw && c.button() == 0;
            if (c.fromRight() >= 0 && c.fromRight() < 14) {
                app.waypoints().change("visibility", w.id(), v -> v.withVisible(!v.visible()));
            } else if (check || c.button() == 1) {
                if (!selected.remove(w.id())) selected.add(w.id());
            } else {
                selected.clear();
                selected.add(w.id());
                app.waypoints().select(w);
                if (c.twice() || narrow() && c.fromRight() != lw) openDetails();
            }
            menu.changed();
        }).rowTip((w, r) -> r < 14 ? t(w.visible() ? "hide" : "show") : r > lw - 24 ? t("markers.check") : "");
        if (reveal != null) {
            for (int i = 0; i < shown.size(); i++) if (shown.get(i).id().equals(reveal)) box.reveal(i);
            reveal = null;
        }
        add(box);

        int by = y + h - Ui.ROW;
        String s = t("waypoints.add");
        int bw = Math.min(lw / 2, Button.width(ui.c, "UI_PLUS", s));
        add(new Button(x, by, bw, "UI_PLUS", s, () -> menu.open(new Create(null))).kind(Button.Kind.PRIMARY)).id("new");
        boolean every = !shown.isEmpty() && shown.stream().allMatch(w -> selected.contains(w.id()));
        String m = selected.size() > 1 && narrow() ? t("edit") : t(every ? "select_none" : "select_all");
        int mw = Math.min(lw - bw - 3, Button.width(ui.c, null, m));
        add(new Button(x + bw + 3, by, mw, null, m, () -> {
            if (selected.size() > 1 && narrow()) openDetails();
            else if (every) selected.clear();
            else for (Waypoint w : shown) selected.add(w.id());
            menu.changed();
        })).id("all").enabled(!shown.isEmpty());
        int cx = x + bw + mw + 9;
        label(selected.size() > 1 ? t("selected", selected.size()) : Integer.toString(shown.size()), cx, by + 4, x + lw - cx, ui.muted());
    }

    private void flip(Runnable r) {
        r.run();
        menu.changed();
    }

    private void choose(String title, List<String> items, Consumer<String> done) {
        menu.open(new Modal.Choose<>(menu, title, items, "", v -> v, (u, v, rx, ry, rw, hovered) -> u.text(v, rx, ry + 4, rw, Ui.SOFT), done));
    }

    private void row(Ui u, Waypoint w, Hit me, int rx, int ry, int rw, boolean hovered) {
        boolean on = selected.contains(w.id());
        u.frame(rx, ry + 6, 10, 10, on ? Ui.CYAN_DARK : Ui.PANEL, on ? Ui.CYAN : Ui.LINE);
        if (on) u.c.fill(rx + 3, ry + 9, rx + 7, ry + 13, Ui.TEXT);
        icon(u, w, rx + 15, ry + 5);
        String far = distance(w, me);
        int tx = rx + 32, fw = u.c.textWidth(far), tw = rw - 32 - 16;
        u.text(w.name(), tx, ry + 2, tw - fw - 6, ws() != null && ws().shown(w) ? Ui.TEXT : Ui.FAINT);
        u.text(far, tx + tw - fw, ry + 2, Ui.SOFT);
        u.text(place(w.x(), w.y(), w.z()) + (w.folder().isEmpty() ? "" : "  " + w.folder()), tx, ry + 12, tw, u.muted());
        u.icon(w.visible() ? "UI_EYE" : "UI_EYE_OFF", rx + rw - 11, ry + 5, hovered ? Ui.SOFT : Ui.FAINT);
    }

    static void icon(Ui u, Waypoint w, int px, int py) {
        if (dev.ander507.chalkline.geom.Colors.luminance(w.color()) < 0.03f) u.c.fill(px - 1, py - 1, px + 13, py + 13, 0xFF52525B);
        u.icon(w.icon() == Symbol.NONE ? "PIN" : w.icon().name(), px, py, w.color());
    }

    private String distance(Waypoint w, Hit me) {
        double d = Waypoints.distance(w, me);
        return Double.isInfinite(d) ? dimensionName(w.dimension()) : WaypointLayer.distance(d);
    }

    private String dimensionName(String id) {
        return switch (id) {
            case Waypoint.OVERWORLD -> t("dimension.overworld");
            case Waypoint.NETHER -> t("dimension.nether");
            case Waypoint.END -> t("dimension.end");
            default -> shortDimension(id);
        };
    }

    private List<String> dimensions(String current) {
        Set<String> out = new LinkedHashSet<>(List.of(Waypoint.OVERWORLD, Waypoint.NETHER, Waypoint.END));
        out.add(current);
        Hit me = app.platform().playerPosition();
        if (me != null) out.add(me.dimension());
        return List.copyOf(out);
    }

    // ---- One ----

    private void one(Form f, Waypoint w) {
        UUID id = w.id();
        boolean locked = ws().locked(w);
        Hit me = app.platform().playerPosition();
        f.heading(w.name());
        f.text(distance(w, me) + "  " + place(w.x(), w.y(), w.z()), Ui.SOFT);
        List<Button> top = new ArrayList<>();
        top.add(f.button("UI_COPY", t("duplicate"), () -> {
            Waypoint now = ws().waypoint(id);
            select(app.waypoints().add(now.copy(UUID.randomUUID(), t("copy_of", now.name()), System.currentTimeMillis()).withProfile(locked ? null : now.profileId())));
        }));
        if (!app.settings().hideCoordinates.get()) top.add(f.button("UI_COPY", t("copy_coordinates"), () -> copy(w.x(), w.y(), w.z())));
        top.add(f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER).enabled(!locked));
        f.buttons(top.toArray(new Button[0]));
        if (locked) f.text(t("markers.locked_container"), ui.muted());

        f.field("name" + id, t("name"), w.name(), Text.NAME, s -> {
            if (!s.isBlank()) change("rename", o -> o.withText(s, o.description()));
            menu.changed();
        });
        f.field("desc" + id, t("description"), w.description(), Text.LINE, s -> change("text", o -> o.withText(o.name(), s)));
        f.choose("icon" + id, t("waypoints.icon"), w.icon() == Symbol.NONE ? "PIN" : w.icon().name(), app.tr(w.icon().key()), () -> menu.open(new IconPicker(w.icon(), v -> change("icon", o -> o.withLook(o.color(), v)))));
        f.color("color" + id, t("color"), w.color(), v -> change("color", o -> o.withLook(v, o.icon())));
        f.toggle(t("visible"), w.visible(), v -> change("visibility", o -> o.withVisible(v)));

        f.heading(t("position"));
        if (app.settings().hideCoordinates.get()) {
            f.text(t("coordinates_hidden"), ui.muted());
        } else {
            f.number("x" + id, "X", w.x(), -Marker.MAX_XZ, Marker.MAX_XZ, v -> change("move", o -> o.withPosition(o.dimension(), v, o.y(), o.z())));
            f.number("y" + id, "Y", w.y(), -Marker.MAX_Y, Marker.MAX_Y, v -> change("move", o -> o.withPosition(o.dimension(), o.x(), v, o.z())));
            f.number("z" + id, "Z", w.z(), -Marker.MAX_XZ, Marker.MAX_XZ, v -> change("move", o -> o.withPosition(o.dimension(), o.x(), o.y(), v)));
        }
        f.cycle("dim" + id, t("waypoints.dimension"), dimensions(w.dimension()), w.dimension(), this::dimensionName, v -> change("move", o -> o.withPosition(v, o.x(), o.y(), o.z())));
        List<Button> move = new ArrayList<>();
        move.add(f.button("UI_TARGET", t("waypoints.move_here"), () -> {
            Hit at = app.platform().playerPosition();
            if (at != null) change("move", o -> o.withPosition(at.dimension(), at.x(), at.y(), at.z()));
        }));
        Waypoint other = w.throughPortal(id, w.name(), 0);
        if (other != null) {
            String there = dimensionName(other.dimension());
            move.add(f.button("PORTAL", t("waypoints.portal_copy", there), () -> {
                Waypoint now = ws().waypoint(id), n = now.throughPortal(UUID.randomUUID(), now.name(), System.currentTimeMillis());
                if (n != null) select(app.waypoints().add(locked ? n.withProfile(null) : n));
            }));
            if (!app.settings().hideCoordinates.get()) move.add(f.button("UI_COPY", t("waypoints.portal_clipboard", there), () -> copy(other.x(), other.y(), other.z())));
        }
        f.buttons(move.toArray(new Button[0]));

        f.heading(t("waypoints.organise"));
        organise(f, id.toString(), w);
        f.heading(t("waypoints.label"));
        f.cycle("detail" + id, t("waypoints.shows"), List.of(Waypoint.Detail.values()), w.detail(), v -> app.tr(v.key()), v -> change("label", o -> o.withDetail(v)));
        range(f, id.toString(), w.range());
        f.heading(t("expiry"));
        f.text(w.expiry().kind() == Expiry.Kind.TIME ? t("expiry.left", duration(Math.max(0, (w.expiry().at() - System.currentTimeMillis()) / 1000)))
                : t(w.expiry().temporary() ? "expiry.until_disconnect" : "expiry.permanent"), ui.muted());
        expiry(f);
    }

    private void copy(int cx, int cy, int cz) {
        app.platform().setClipboard(cx + " " + cy + " " + cz);
        menu.notice(t("copied"));
    }

    private void range(Form f, String id, int range) {
        f.number("range" + id, t("waypoints.range"), range, 0, Waypoint.MAX_RANGE, v -> change("label", o -> o.withRange(v)));
        f.text(t("waypoints.range_text", app.settings().waypointRange.get()), Ui.FAINT);
    }

    /** Profile, folder and category; {@code one} is null for several waypoints. */
    private void organise(Form f, String id, Waypoint one) {
        f.choose("folder" + id, t("waypoints.folder"), "UI_PROFILES", one == null ? t("choose") : one.folder().isEmpty() ? t("waypoints.no_folder") : one.folder(), () -> {
            String none = t("waypoints.no_folder"), fresh = t("waypoints.new_folder");
            List<String> choices = new ArrayList<>(List.of(none, fresh));
            choices.addAll(app.waypoints().folders());
            choose(t("waypoints.folder"), choices, v -> {
                if (v == fresh) menu.open(new Modal.Prompt(menu, fresh, "", Text.NAME, t("create"), n -> change("folder", o -> o.withFolder(n))));
                else change("folder", o -> o.withFolder(v == none ? "" : v));
            });
        });
        f.cycle("category" + id, t("waypoints.category"), List.of(Waypoint.Category.values()), one == null ? Waypoint.Category.PLACE : one.category(), v -> app.tr(v.key()),
                v -> change("category", o -> o.withCategory(v)));
        f.choose("profile" + id, t("waypoints.profile"), "UI_PROFILES", one == null ? t("choose") : app.waypoints().profileName(one), () -> {
            List<Profile> choices = new ArrayList<>(ws().profiles());
            choices.add(0, null);
            String none = app.tr("chalkline.waypoint.no_profile");
            menu.open(new Modal.Choose<Profile>(menu, t("waypoints.profile"), choices, "", p -> p == null ? none : p.name(),
                    (u, p, rx, ry, rw, hovered) -> u.text(p == null ? none : p.name(), rx, ry + 4, rw, Ui.SOFT),
                    p -> change("move", o -> o.withProfile(p == null ? null : p.id()))));
        });
    }

    private void expiry(Form f) {
        List<Button> out = new ArrayList<>();
        for (int s : EXPIRY_CHOICES) out.add(f.button(null, expiryName(s), () -> change("expiry", o -> o.withExpiry(Expiry.in(s, System.currentTimeMillis())))));
        out.add(f.button(null, t("expiry.custom"), () -> menu.open(new Modal.Prompt(menu, t("expiry.custom_title"), "", 6, t("apply"), v -> {
            try {
                int minutes = Math.max(1, Math.min(Expiry.MAX_SECONDS / 60, Integer.parseInt(v)));
                change("expiry", o -> o.withExpiry(Expiry.in(minutes * 60, System.currentTimeMillis())));
            } catch (NumberFormatException e) {
                menu.notice(t("not_a_number"));
            }
        }))));
        f.buttons(out.toArray(new Button[0]));
    }

    // ---- Several ----

    private Collection<Waypoint> chosen() {
        List<Waypoint> out = new ArrayList<>();
        for (UUID id : selected) if (ws().waypoint(id) != null) out.add(ws().waypoint(id));
        return out;
    }

    /** Changes everything that is selected, as one step to undo. */
    private void change(String key, UnaryOperator<Waypoint> op) {
        if (ws() != null) app.waypoints().change(key, chosen(), op);
    }

    private void many(Form f) {
        f.heading(t("selected", selected.size()));
        f.buttons(f.button("UI_EYE", t("show"), () -> change("visibility", o -> o.withVisible(true))),
                f.button("UI_EYE_OFF", t("hide"), () -> change("visibility", o -> o.withVisible(false))),
                f.button("UI_TRANSFER", t("export"), () -> {
                    menu.page(TransferPage.class).exportWaypoints(selected);
                    menu.go("transfer");
                }),
                f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER));
        Waypoint first = chosen().iterator().next();
        f.choose("manyicon", t("waypoints.icon"), first.icon() == Symbol.NONE ? "PIN" : first.icon().name(), t("choose"), () -> menu.open(new IconPicker(first.icon(), v -> change("icon", o -> o.withLook(o.color(), v)))));
        f.color("manycolor", t("color"), first.color(), v -> change("color", o -> o.withLook(v, o.icon())));
        organise(f, "many", null);
        f.cycle("manydetail", t("waypoints.shows"), List.of(Waypoint.Detail.values()), first.detail(), v -> app.tr(v.key()), v -> change("label", o -> o.withDetail(v)));
        range(f, "many", first.range());
        f.heading(t("expiry"));
        expiry(f);
    }

    @Override
    protected void deletePressed() {
        if (ws() == null || selected.isEmpty() || !app.settings().waypoints.get()) return;
        Edit e = Marking.delete("chalkline.edit.remove_waypoint", ws(), chosen());
        int n = e.changes().size();
        if (n == 0) {
            menu.notice(t("markers.locked"));
            return;
        }
        menu.confirmDelete(n, t("waypoints.delete_title"), t("waypoints.delete_text", n), () -> {
            app.apply(e);
            selected.clear();
            menu.notice(t("deleted", n));
        });
    }

    /** From the key, where it is always asked about. */
    void confirmDelete(Waypoint w) {
        select(w);
        menu.open(new Modal.Confirm(menu, t("waypoints.delete_title"), t("waypoints.delete_one", w.name()), t("delete"), true, () -> {
            Waypoint now = ws() == null ? null : ws().waypoint(w.id());
            if (now == null) return;
            if (ws().locked(now)) menu.notice(t("markers.locked"));
            else app.apply(Marking.delete("chalkline.edit.remove_waypoint", ws(), List.of(now)));
        }));
    }

    void create(Hit target) {
        menu.open(new Create(target));
    }

    /** Name and place of a new waypoint: where the player stands, the visible block they pointed at, or typed. */
    private final class Create extends Modal {
        private final Hit target, here;
        private String name = "", dimension = Waypoint.OVERWORLD;
        private int px, py, pz;

        Create(Hit target) {
            super(WaypointsPage.this.menu, WaypointsPage.this.t("waypoints.new"), 250, 176);
            this.target = target;
            here = app.platform().playerPosition();
            take(target != null ? target : here);
        }

        private void take(Hit at) {
            if (at == null) return;
            dimension = at.dimension();
            px = at.x();
            py = at.y();
            pz = at.z();
        }

        @Override
        protected void build() {
            Form f = new Form(this, x + 6, y + 23, w - 12);
            Field n = f.field("newname", WaypointsPage.this.t("name"), name, Text.NAME, s -> name = s).onChange(s -> name = s);
            if (focus == null) focus = n;
            boolean secret = app.settings().hideCoordinates.get();
            if (secret) {
                f.text(WaypointsPage.this.t("coordinates_hidden"), ui.muted());
            } else {
                f.number("newx", "X", px, -Marker.MAX_XZ, Marker.MAX_XZ, v -> px = v);
                f.number("newy", "Y", py, -Marker.MAX_Y, Marker.MAX_Y, v -> py = v);
                f.number("newz", "Z", pz, -Marker.MAX_XZ, Marker.MAX_XZ, v -> pz = v);
            }
            f.cycle("newdim", WaypointsPage.this.t("waypoints.dimension"), dimensions(dimension), dimension, WaypointsPage.this::dimensionName, v -> {
                dimension = v;
                menu.changed();
            });
            f.buttons(f.button("UI_TARGET", WaypointsPage.this.t("waypoints.at_me"), () -> move(here)).enabled(here != null),
                    f.button("UI_MARKERS", WaypointsPage.this.t("waypoints.at_block"), () -> move(target)).enabled(target != null));
            footer(WaypointsPage.this.t("create"), Button.Kind.PRIMARY, true, this::accept);
        }

        private void move(Hit at) {
            take(at);
            menu.changed();
        }

        private void accept() {
            Waypoint w = app.waypoints().create(new Hit(dimension, px, py, pz, dev.ander507.chalkline.model.Face.UP, px, py, pz, dev.ander507.chalkline.model.Box.FULL, 0), name);
            if (w != null) select(w);
        }

        @Override
        boolean key(Key key, boolean shift, boolean ctrl) {
            if (key == Key.ENTER && focus != null && focus.textInput()) {
                leave(); // Commits what is being typed
                close();
                accept();
                return true;
            }
            return super.key(key, shift, ctrl);
        }
    }

    /** The waypoint icons first, then the rest of the marker symbols. */
    private final class IconPicker extends Modal {
        private static final int COLUMNS = 9;
        private final Symbol now;
        private final Consumer<Symbol> done;
        private final List<Symbol> all = new ArrayList<>(Symbol.PLACES);

        IconPicker(Symbol now, Consumer<Symbol> done) {
            super(WaypointsPage.this.menu, WaypointsPage.this.t("waypoints.icon"), COLUMNS * 25 + 11, 24 + 4 * 25 + 4);
            this.now = now;
            this.done = done;
            for (Symbol s : Symbol.values()) if (s != Symbol.NONE && !all.contains(s)) all.add(s);
        }

        @Override
        protected void build() {
            for (int i = 0; i < all.size(); i++) {
                Symbol s = all.get(i);
                Button b = new Button(x + 7 + i % COLUMNS * 25, y + 22 + i / COLUMNS * 25, 22, s.name(), "", () -> {
                    close();
                    done.accept(s);
                }).on(s == now);
                b.h = 22;
                b.tip = app.tr(s.key());
                b.id = "icon" + i;
                add(b);
            }
        }
    }
}
