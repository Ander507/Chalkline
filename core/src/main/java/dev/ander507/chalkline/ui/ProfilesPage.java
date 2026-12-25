package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Marking;
import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;

/** Profiles with their groups indented below them. */
final class ProfilesPage extends Page {
    /** A profile, or one of its groups. */
    record Row(Profile profile, Group group) {
        UUID id() {
            return group == null ? profile.id() : group.id();
        }
    }

    private UUID selected;

    ProfilesPage(MenuView menu) {
        super(menu);
    }

    static List<Row> rows(Workspace ws) {
        List<Row> out = new ArrayList<>();
        for (Profile p : ws.profiles()) {
            out.add(new Row(p, null));
            for (Group g : ws.groupsOf(p.id())) out.add(new Row(p, g));
        }
        return out;
    }

    static Modal chooser(MenuView menu, String title, BiConsumer<Profile, Group> done) {
        return new Modal.Choose<>(menu, title, rows(menu.app.workspace()), "", r -> r.group() == null ? r.profile().name() : r.group().name(),
                (u, r, rx, ry, rw, hovered) -> row(u, r, rx, ry + 2, rw, Ui.SOFT), r -> done.accept(r.profile(), r.group()));
    }

    private static void row(Ui u, Row r, int rx, int ry, int rw, int color) {
        if (r.group() == null) {
            u.icon(r.profile().icon() == Symbol.NONE ? "UI_PROFILES" : r.profile().icon().name(), rx, ry, r.profile().color() | 0xFF000000);
            u.text(r.profile().name(), rx + 17, ry + 2, rw - 17, color);
        } else {
            u.swatch(rx + 18, ry + 2, 8, 8, r.group().color() | 0xFF000000);
            u.text(r.group().name(), rx + 31, ry + 2, rw - 31, color);
        }
    }

    @Override
    protected void content() {
        List<Row> rows = rows(ws());
        Row now = null;
        for (Row r : rows) if (r.id().equals(selected)) now = r;
        if (now == null && ws().activeProfile() != null) {
            now = new Row(ws().activeProfile(), ws().activeGroup());
            selected = now.id();
        }
        if (showList()) {
            int lw = listWidth();
            add(new ListBox<>(x, y, lw, h - 19, "profiles", rows, 18, (u, r, rx, ry, rw, hovered) -> {
                boolean visible = r.profile().visible() && (r.group() == null || r.group().visible());
                row(u, r, rx, ry + 3, rw - 44, visible ? Ui.TEXT : Ui.FAINT);
                boolean active = app.workspace() != null && r.profile().equals(app.workspace().activeProfile())
                        && java.util.Objects.equals(r.group(), app.workspace().activeGroup());
                if (active) u.icon("UI_EDIT", rx + rw - 41, ry + 3, Ui.CYAN);
                if (r.group() == null ? r.profile().locked() : r.group().locked()) u.icon("UI_LOCK", rx + rw - 26, ry + 3, Ui.FAINT);
                u.icon((r.group() == null ? r.profile().visible() : r.group().visible()) ? "UI_EYE" : "UI_EYE_OFF", rx + rw - 11, ry + 3, hovered ? Ui.SOFT : Ui.FAINT);
            }).selected(r -> r.id().equals(selected)).onClick(c -> {
                Row r = c.item();
                if (c.fromRight() < 14) {
                    if (r.group() == null) profile("visibility", r.id(), p -> p.withVisible(!p.visible()));
                    else group("visibility", r.id(), g -> g.withVisible(!g.visible()));
                } else {
                    selected = r.id();
                    if (c.twice()) activate(r);
                    else if (narrow() && c.fromRight() != lw) openDetails();
                }
                menu.changed();
            }).rowTip((r, right) -> right < 14 ? t("toggle_visible") : right > 34 && right < 48 && r.profile().equals(ws().activeProfile())
                    && java.util.Objects.equals(r.group(), ws().activeGroup()) ? t("profiles.active") : ""));
            String np = t("profiles.new");
            int bw = Math.min(lw, Button.width(ui.c, "UI_PLUS", np));
            add(new Button(x, y + h - Ui.ROW, bw, "UI_PLUS", np, () -> menu.open(new Modal.Prompt(menu, np, "", Text.NAME, t("create"), name -> {
                Profile p = Profile.create(name, 0xFF22D3EE, System.currentTimeMillis(), nextOrder());
                app.apply(Edit.create("chalkline.edit.add_profile", p));
                app.activate(p, null);
                selected = p.id();
            })))).id("newprofile");
        }
        Form f = details("profile" + selected);
        if (f == null) return;
        if (now == null) f.text(t("profiles.none"), Ui.FAINT);
        else if (now.group() == null) profileForm(f, now.profile());
        else groupForm(f, now.profile(), now.group());
        endScroll();
    }

    private int nextOrder() {
        int max = -1;
        for (Profile p : ws().profiles()) max = Math.max(max, p.order());
        return max + 1;
    }

    private void activate(Row r) {
        app.activate(r.profile(), r.group());
        menu.notice(app.tr("chalkline.message.marking_in", app.containerName()));
    }

    private void profile(String key, UUID id, UnaryOperator<Profile> op) {
        Profile p = ws() == null ? null : ws().profile(id);
        if (p != null) app.apply(Edit.update("chalkline.edit." + key, p, op.apply(p)));
    }

    private void group(String key, UUID id, UnaryOperator<Group> op) {
        Group g = ws() == null ? null : ws().group(id);
        if (g != null) app.apply(Edit.update("chalkline.edit." + key, g, op.apply(g)));
    }

    private void profileForm(Form f, Profile p) {
        UUID id = p.id();
        f.heading(p.name());
        boolean active = p.equals(ws().activeProfile()) && ws().activeGroup() == null;
        f.buttons(f.button("UI_EDIT", t(active ? "profiles.marking_here" : "profiles.mark_here"), () -> {
                    activate(new Row(ws().profile(id), null));
                    menu.changed();
                }).kind(active ? Button.Kind.NORMAL : Button.Kind.PRIMARY).enabled(!active),
                f.button("UI_PLUS", t("groups.new"), () -> menu.open(new Modal.Prompt(menu, t("groups.new"), "", Text.NAME, t("create"), name -> {
                    Group g = Group.create(id, name, 0xFFA1A1AA, ws().groupsOf(id).stream().mapToInt(Group::order).max().orElse(-1) + 1);
                    app.apply(Edit.create("chalkline.edit.add_group", g));
                    selected = g.id();
                }))).enabled(!p.locked()));
        int markers = 0;
        for (Marker m : ws().markers()) if (m.profileId().equals(id)) markers++;
        f.text(t("profiles.contents", markers, ws().groupsOf(id).size()), ui.muted());
        f.field("name" + id, t("name"), p.name(), Text.NAME, s -> {
            if (!s.isBlank()) profile("rename", id, v -> v.withText(s, v.description(), v.notes()));
            menu.changed();
        });
        f.field("desc" + id, t("description"), p.description(), Text.LINE, s -> profile("text", id, v -> v.withText(v.name(), s, v.notes())));
        f.color("color" + id, t("color"), p.color(), c -> profile("color", id, v -> v.withLook(v.icon(), c)));
        f.choose("icon" + id, t("icon"), p.icon() == Symbol.NONE ? "UI_PROFILES" : p.icon().name(), app.tr(p.icon().key()),
                () -> menu.open(new SymbolPicker(menu, p.icon(), s -> profile("icon", id, v -> v.withLook(s, v.color())))));
        f.toggle(t("visible"), p.visible(), v -> profile("visibility", id, o -> o.withVisible(v)));
        f.toggle(t("profiles.locked"), p.locked(), v -> profile("lock", id, o -> o.withLocked(v)));
        f.gap(2);
        f.area("notes" + id, t("profiles.notes"), p.notes(), Text.BODY, 56, s -> profile("text", id, v -> v.withText(v.name(), v.description(), s)));
        java.time.format.DateTimeFormatter day = java.time.format.DateTimeFormatter.ofLocalizedDateTime(java.time.format.FormatStyle.MEDIUM, java.time.format.FormatStyle.SHORT)
                .withZone(java.time.ZoneId.systemDefault());
        f.text(t("profiles.dates", day.format(java.time.Instant.ofEpochMilli(p.created())), day.format(java.time.Instant.ofEpochMilli(p.modified()))), Ui.FAINT);
        f.buttons(f.button("UI_COPY", t("duplicate"), () -> {
                    Edit e = Marking.duplicate(ws(), ws().profile(id), t("copy_of", p.name()), System.currentTimeMillis());
                    app.apply(e);
                    selected = e.changes().get(0).after().id();
                }),
                f.button("UI_TRANSFER", t("export"), () -> {
                    menu.page(TransferPage.class).exportProfile(id);
                    menu.go("transfer");
                }),
                f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER));
    }

    private void groupForm(Form f, Profile p, Group g) {
        UUID id = g.id();
        f.heading(g.name());
        boolean active = p.equals(ws().activeProfile()) && g.equals(ws().activeGroup());
        f.buttons(f.button("UI_EDIT", t(active ? "profiles.marking_here" : "profiles.mark_here"), () -> {
            activate(new Row(ws().profile(p.id()), ws().group(id)));
            menu.changed();
        }).kind(active ? Button.Kind.NORMAL : Button.Kind.PRIMARY).enabled(!active));
        int markers = 0;
        for (Marker m : ws().markers()) if (id.equals(m.groupId())) markers++;
        f.text(t("groups.contents", markers, p.name()), ui.muted());
        f.field("name" + id, t("name"), g.name(), Text.NAME, s -> {
            if (!s.isBlank()) group("rename", id, v -> v.withName(s));
            menu.changed();
        });
        f.color("color" + id, t("color"), g.color(), c -> group("color", id, v -> v.withColor(c)));
        f.toggle(t("visible"), g.visible(), v -> group("visibility", id, o -> o.withVisible(v)));
        f.toggle(t("groups.locked"), g.locked(), v -> group("lock", id, o -> o.withLocked(v)));
        f.gap(2);
        f.buttons(f.button("UI_UP", t("move_up"), () -> move(g, -1)), f.button("UI_DOWN", t("move_down"), () -> move(g, 1)),
                f.button("UI_HASH", t("markers.renumber"), () -> app.apply(Marking.renumber(ws(), p.id(), id, 1))),
                f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER));
    }

    private void move(Group g, int d) {
        List<Group> all = new ArrayList<>(ws().groupsOf(g.profileId()));
        int i = all.indexOf(ws().group(g.id())), j = i + d;
        if (i < 0 || j < 0 || j >= all.size()) return;
        java.util.Collections.swap(all, i, j);
        List<Change> changes = new ArrayList<>();
        for (int k = 0; k < all.size(); k++) if (all.get(k).order() != k) changes.add(new Change(all.get(k), all.get(k).withOrder(k)));
        app.apply(new Edit("chalkline.edit.reorder", changes));
    }

    @Override
    protected void deletePressed() {
        if (ws() == null) return;
        Profile p = ws().profile(selected);
        Group g = ws().group(selected);
        if (p == null && g == null) return;
        if (ws().locked(p != null ? p : g)) {
            menu.notice(t("unlock_first"));
            return;
        }
        String name = p != null ? p.name() : g.name();
        Edit e = Marking.delete(p != null ? "chalkline.edit.remove_profile" : "chalkline.edit.remove_group", ws(), List.of(p != null ? p : g));
        // Always asks: a profile takes everything in it along
        menu.open(new Modal.Confirm(menu, t("delete_named", name), t("profiles.delete_text", e.changes().size() - 1), t("delete"), true, () -> {
            app.apply(e);
            if (ws().profiles().isEmpty()) {
                app.apply(Edit.create("chalkline.edit.add_profile", Profile.create(app.tr("chalkline.profile.default"), 0xFF22D3EE, System.currentTimeMillis(), 0)));
            }
            selected = null;
        }));
    }
}
