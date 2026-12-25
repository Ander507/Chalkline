package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Marking;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.geom.Colors;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Text;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

final class MarkersPage extends Page {
    private enum Scope { ACTIVE, ALL, TEMPORARY, HIDDEN }

    private enum Sort { NEWEST, OLDEST, NAME, NUMBER, TYPE, COLOR, NEAREST }

    private final Set<UUID> selected = new LinkedHashSet<>();
    private String search = "";
    private Scope scope = Scope.ACTIVE;
    private Sort sort = Sort.NEWEST;
    private List<Marker> shown = List.of();
    private UUID reveal;

    MarkersPage(MenuView menu) {
        super(menu);
    }

    void select(Marker m) {
        selected.clear();
        selected.add(m.id());
        reveal = m.id();
        if (ws().activeProfile() == null || !m.profileId().equals(ws().activeProfile().id())) scope = Scope.ALL;
        openDetails();
    }

    private List<Marker> filtered() {
        String q = search.trim().toLowerCase(Locale.ROOT);
        UUID active = ws().activeProfile() == null ? null : ws().activeProfile().id();
        List<Marker> out = new ArrayList<>();
        for (Marker m : ws().markers()) {
            boolean in = switch (scope) {
                case ACTIVE -> m.profileId().equals(active);
                case ALL -> true;
                case TEMPORARY -> m.expiry().temporary();
                case HIDDEN -> !ws().shown(m);
            };
            if (in && (q.isEmpty() || matches(m, q))) out.add(m);
        }
        var me = app.platform().playerPosition();
        out.sort(switch (sort) {
            case NEWEST -> Comparator.comparingLong(Marker::created).reversed();
            case OLDEST -> Comparator.comparingLong(Marker::created);
            case NAME -> Comparator.comparing((Marker m) -> markerName(m).toLowerCase(Locale.ROOT));
            case NUMBER -> Comparator.comparingInt((Marker m) -> m.type() == MarkerType.NUMBER ? m.number() : Integer.MAX_VALUE).thenComparingLong(Marker::created);
            case TYPE -> Comparator.comparing(Marker::type).thenComparingLong(Marker::created);
            case COLOR -> Comparator.comparingDouble((Marker m) -> Colors.toHsv(m.style().lineColor())[0]);
            case NEAREST -> Comparator.comparingDouble((Marker m) -> {
                if (me == null || !me.dimension().equals(m.dimension())) return Double.MAX_VALUE;
                double dx = m.x() - me.x(), dy = m.y() - me.y(), dz = m.z() - me.z();
                return dx * dx + dy * dy + dz * dz;
            });
        });
        return out;
    }

    private boolean matches(Marker m, String q) {
        if (markerName(m).toLowerCase(Locale.ROOT).contains(q) || m.description().toLowerCase(Locale.ROOT).contains(q)) return true;
        Profile p = ws().profile(m.profileId());
        Group g = ws().group(m.groupId());
        return p != null && p.name().toLowerCase(Locale.ROOT).contains(q) || g != null && g.name().toLowerCase(Locale.ROOT).contains(q)
                || !app.settings().hideCoordinates.get() && (m.x() + " " + m.y() + " " + m.z()).contains(q);
    }

    @Override
    protected void content() {
        selected.removeIf(id -> ws().marker(id) == null);
        shown = filtered();
        if (showList()) list();
        Form f = details("marker" + (selected.size() == 1 ? selected.iterator().next() : ""));
        if (f == null) return;
        if (selected.isEmpty()) f.text(t("markers.pick"), Ui.FAINT);
        else if (selected.size() == 1) one(f, ws().marker(selected.iterator().next()));
        else many(f);
        endScroll();
    }

    private void list() {
        int lw = listWidth(), half = (lw - 3) / 2;
        add(new Field(x, y, lw, "search", search, 64, clipboard()).hint(t("markers.search")).onChange(s -> {
            search = s;
            menu.changed();
        }));
        add(new Cycle<>(x, y + 19, half, List.of(Scope.values()), scope, v -> t("markers.scope." + key(v)), v -> {
            scope = v;
            menu.changed();
        })).id("scope");
        add(new Cycle<>(x + half + 3, y + 19, lw - half - 3, List.of(Sort.values()), sort, v -> t("markers.sort." + key(v)), v -> {
            sort = v;
            menu.changed();
        })).id("sort");
        int ly = y + 38;
        ListBox<Marker> box = new ListBox<>(x, ly, lw, y + h - ly - 19, "markers", shown, 22, this::row);
        box.empty(t(ws().markers().isEmpty() ? "markers.none" : "markers.no_match", app.keyName(dev.ander507.chalkline.app.Action.MARK)));
        box.selected(m -> selected.contains(m.id())).onClick(c -> {
            Marker m = c.item();
            boolean eye = c.fromRight() < 14 && c.fromRight() >= 0;
            boolean check = c.fromRight() > lw - 24 && c.fromRight() < lw && c.button() == 0 && c.fromRight() != lw;
            if (eye) {
                marker("visibility", m.id(), v -> v.withVisible(!v.visible()));
            } else if (check || c.button() == 1) {
                if (!selected.remove(m.id())) selected.add(m.id());
            } else {
                selected.clear();
                selected.add(m.id());
                if (c.twice() || narrow() && c.fromRight() != lw) openDetails();
            }
            menu.changed();
        }).rowTip((m, r) -> r < 14 ? t(m.visible() ? "hide" : "show") : r > lw - 24 ? t("markers.check") : "");
        if (reveal != null) {
            for (int i = 0; i < shown.size(); i++) if (shown.get(i).id().equals(reveal)) box.reveal(i);
            reveal = null;
        }
        add(box);
        int by = y + h - Ui.ROW;
        boolean all = !shown.isEmpty() && shown.stream().allMatch(m -> selected.contains(m.id()));
        String s = t(all ? "select_none" : "select_all");
        int bw = Math.min(lw, Button.width(ui.c, null, s));
        add(new Button(x, by, bw, null, s, () -> {
            if (all) selected.clear();
            else for (Marker m : shown) selected.add(m.id());
            menu.changed();
        })).id("all").enabled(!shown.isEmpty());
        String count = selected.size() > 1 ? t("selected", selected.size()) : t("markers.count", shown.size());
        label(count, x + bw + 6, by + 4, lw - bw - 6, ui.muted());
        if (narrow() && selected.size() > 1) {
            String e = t("edit");
            int ew = Button.width(ui.c, null, e);
            add(new Button(x + lw - ew, by, ew, null, e, () -> {
                openDetails();
                menu.changed();
            })).id("editmany");
        }
    }

    private void row(Ui u, Marker m, int rx, int ry, int rw, boolean hovered) {
        boolean on = selected.contains(m.id());
        u.frame(rx, ry + 6, 10, 10, on ? Ui.CYAN_DARK : Ui.PANEL, on ? Ui.CYAN : Ui.LINE);
        if (on) u.c.fill(rx + 3, ry + 9, rx + 7, ry + 13, Ui.TEXT);
        boolean visible = ws() != null && ws().shown(m);
        markerIcon(u, m, rx + 15, ry + 5);
        int tx = rx + 32, tw = rw - 32 - 16;
        u.text(markerName(m), tx, ry + 2, tw, visible ? Ui.TEXT : Ui.FAINT);
        String sub = place(m.x(), m.y(), m.z());
        if (m.expiry().kind() == Expiry.Kind.TIME) sub = duration(Math.max(0, (m.expiry().at() - System.currentTimeMillis()) / 1000)) + "  " + sub;
        else if (m.expiry().temporary()) sub = t("expiry.disconnect") + "  " + sub;
        u.text(sub, tx, ry + 12, tw, u.muted());
        if (m.locked()) u.icon("UI_LOCK", rx + rw - 26, ry + 5, Ui.FAINT);
        u.icon(m.visible() ? "UI_EYE" : "UI_EYE_OFF", rx + rw - 11, ry + 5, hovered ? Ui.SOFT : Ui.FAINT);
    }

    private void one(Form f, Marker m) {
        UUID id = m.id();
        boolean locked = ws().locked(m);
        f.heading(markerName(m));
        Button lock = f.button(m.locked() ? "UI_UNLOCK" : "UI_LOCK", t(m.locked() ? "unlock" : "lock"), () -> marker("lock", id, v -> v.withLocked(!v.locked())));
        Button copy = f.button("UI_COPY", t("markers.use_style"), () -> {
            app.pickStyle(ws().marker(id));
            menu.notice(t("markers.style_picked"));
        });
        copy.tip = t("markers.use_style.tooltip");
        f.buttons(lock, copy, f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER).enabled(!locked));
        if (locked) f.text(t(m.locked() ? "markers.locked" : "markers.locked_container"), ui.muted());
        f.field("label" + id, t("label"), m.label(), Text.LABEL, s -> marker("text", id, v -> v.withText(s, v.description())));
        f.field("desc" + id, t("description"), m.description(), Text.LINE, s -> marker("text", id, v -> v.withText(v.label(), s)));
        f.cycle("mtype" + id, t("type"), List.of(MarkerType.values()), m.type(), v -> app.tr(v.key()), v -> marker("type", id, o -> {
            Marker n = o.withType(v);
            return v == MarkerType.NUMBER && o.number() == 0 ? n.withNumber(Math.max(1, app.nextNumber())) : n;
        }));
        if (m.type() == MarkerType.NUMBER) {
            f.number("number" + id, t("markers.number"), m.number(), 1, Marker.MAX_NUMBER, v -> {
                Marker now = ws().marker(id);
                if (now != null && !ws().locked(now)) app.apply(Marking.setNumber(ws(), now, v));
            });
            f.buttons(f.button("UI_UP", t("markers.earlier"), () -> app.apply(Marking.moveNumber(ws(), ws().marker(id), -1))),
                    f.button("UI_DOWN", t("markers.later"), () -> app.apply(Marking.moveNumber(ws(), ws().marker(id), 1))),
                    f.button("UI_HASH", t("markers.renumber"), () -> app.apply(Marking.renumber(ws(), m.profileId(), m.groupId(), 1))));
        }
        groupChooser(f, "group" + id, m);
        f.toggle(t("visible"), m.visible(), v -> marker("visibility", id, o -> o.withVisible(v)));

        f.heading(t("style"));
        styleForm(f, "style" + id, m.type(), m.style(), op -> marker("style", id, o -> o.withStyle(op.apply(o.style()))));

        f.heading(t("expiry"));
        f.text(m.expiry().kind() == Expiry.Kind.TIME ? t("expiry.left", duration(Math.max(0, (m.expiry().at() - System.currentTimeMillis()) / 1000)))
                : t(m.expiry().temporary() ? "expiry.until_disconnect" : "expiry.permanent"), ui.muted());
        f.buttons(expiryButtons(f, op -> marker("expiry", id, op)));

        f.heading(t("position"));
        f.text(place(m.x(), m.y(), m.z()) + "  " + shortDimension(m.dimension()) + (m.type() == MarkerType.BLOCK ? "" : "  " + app.tr("chalkline.face." + key(m.face()))), Ui.SOFT);
        if (!app.settings().hideCoordinates.get()) f.buttons(f.button("UI_COPY", t("copy_coordinates"), () -> {
            app.platform().setClipboard(m.x() + " " + m.y() + " " + m.z());
            menu.notice(t("copied"));
        }));
    }

    private Button[] expiryButtons(Form f, java.util.function.Consumer<UnaryOperator<Marker>> change) {
        List<Button> out = new ArrayList<>();
        for (int s : EXPIRY_CHOICES) out.add(f.button(null, expiryName(s), () -> change.accept(o -> o.withExpiry(Expiry.in(s, System.currentTimeMillis())))));
        out.add(f.button(null, t("expiry.custom"), () -> menu.open(new Modal.Prompt(menu, t("expiry.custom_title"), "", 6, t("apply"), v -> {
            try {
                int minutes = Math.max(1, Math.min(Expiry.MAX_SECONDS / 60, Integer.parseInt(v)));
                change.accept(o -> o.withExpiry(Expiry.in(minutes * 60, System.currentTimeMillis())));
            } catch (NumberFormatException e) {
                menu.notice(t("not_a_number"));
            }
        }))));
        return out.toArray(new Button[0]);
    }

    private void groupChooser(Form f, String id, Marker one) {
        Profile p = one == null ? null : ws().profile(one.profileId());
        Group g = one == null ? null : ws().group(one.groupId());
        String now = p == null ? t("choose") : g == null ? p.name() : p.name() + " / " + g.name();
        f.choose(id, t("markers.in"), "UI_PROFILES", now, () -> menu.open(ProfilesPage.chooser(menu, t("markers.move_to"), (np, ng) -> {
            if (ws().lockedContainer(np.id(), ng == null ? null : ng.id())) {
                menu.notice(t("target_locked"));
                return;
            }
            app.apply(Marking.update("chalkline.edit.move", ws(), chosen(), m -> m.withParent(m.id(), np.id(), ng == null ? null : ng.id())));
        })));
    }

    private Collection<Marker> chosen() {
        List<Marker> out = new ArrayList<>();
        for (UUID id : selected) if (ws().marker(id) != null) out.add(ws().marker(id));
        return out;
    }

    private void bulk(String key, UnaryOperator<Marker> op) {
        app.apply(Marking.update("chalkline.edit." + key, ws(), chosen(), op));
    }

    private void many(Form f) {
        f.heading(t("selected", selected.size()));
        f.buttons(f.button("UI_EYE", t("show"), () -> bulk("visibility", m -> m.withVisible(true))),
                f.button("UI_EYE_OFF", t("hide"), () -> bulk("visibility", m -> m.withVisible(false))),
                f.button("UI_LOCK", t("lock"), () -> bulk("lock", m -> m.withLocked(true))),
                f.button("UI_UNLOCK", t("unlock"), () -> bulk("lock", m -> m.withLocked(false))),
                f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER));
        groupChooser(f, "manygroup", null);
        f.heading(t("style"));
        f.buttons(f.button("UI_COPY", t("markers.apply_tool", app.presetName(app.tool())), () -> {
            Style s = app.tool().style();
            bulk("style", m -> m.withStyle(s));
        }));
        Marker first = chosen().iterator().next();
        styleForm(f, "manystyle", first.type(), first.style(), op -> bulk("style", m -> m.withStyle(op.apply(m.style()))));
        f.heading(t("expiry"));
        f.buttons(expiryButtons(f, op -> bulk("expiry", op)));
    }

    @Override
    protected void deletePressed() {
        if (ws() == null || selected.isEmpty()) return;
        Edit e = Marking.delete("chalkline.edit.remove_marker", ws(), chosen());
        int n = e.changes().size(), locked = selected.size() - n;
        if (n == 0) {
            menu.notice(t("markers.locked"));
            return;
        }
        String text = locked > 0 ? t("markers.delete_locked", n, locked) : t("markers.delete_text", n);
        menu.confirmDelete(n, t("markers.delete_title"), text, () -> {
            app.apply(e);
            selected.clear();
            menu.notice(t("deleted", n));
        });
    }
}
