package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Preset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** What the next press of the mark key does, and the switches people reach for most. */
final class HomePage extends Page {
    HomePage(MenuView menu) {
        super(menu);
    }

    @Override
    protected void content() {
        beginScroll("home", x, y, w, h);
        int cw = Math.min(w - 6, 380), cy = y + 1, cx = x + 1;
        if (!app.settings().onboardingDone) {
            int from = cy;
            int end = cy + 6 + Ui.wrap(ui.c, t("home.first", app.keyName(Action.MARK), app.keyName(Action.WHEEL)), cw - 14).size() * 10 + 4;
            add(new Custom(cx, from, cw, end - from, (u, px, py, pw, ph) -> {
                u.c.fill(px, py, px + pw, py + ph, Ui.WELL);
                u.c.fill(px, py, px + 2, py + ph, Ui.CYAN);
            }));
            paragraph(t("home.first", app.keyName(Action.MARK), app.keyName(Action.WHEEL)), cx + 8, cy + 6, cw - 14, Ui.SOFT);
            cy = end + 6;
        }
        Preset tool = app.tool();
        Form f = new Form(this, cx, cy, cw);
        f.heading(t("home.tool"));
        cy = f.y;
        add(new Custom(cx, cy, 28, 28, (u, px, py, pw, ph) -> {
            u.frame(px, py, pw, ph, Ui.WELL, Ui.LINE);
            styleIcon(u, app.tool().type(), app.tool().style(), px + 8, py + 8);
        }));
        label(app.presetName(tool), cx + 34, cy + 4, cw - 34 - 64, Ui.TEXT);
        label(t("home.press", app.keyName(Action.MARK), app.tr(tool.type().key())), cx + 34, cy + 15, cw - 34 - 64, ui.muted());
        add(new Button(cx + cw - 60, cy + 6, 60, null, t("home.change"), () -> menu.go("presets"))).id("change");
        cy += 34;
        int n = MarkerType.values().length, bw = (cw - (n - 1) * 3) / n;
        for (MarkerType type : MarkerType.values()) {
            add(new Button(cx + type.ordinal() * (bw + 3), cy, bw, null, app.tr(type.key()), () -> {
                app.setType(type);
                menu.changed();
            }).on(tool.type() == type)).id("type" + type).tip(app.tr(type.key() + ".tooltip"));
        }
        f.y = cy + Ui.ROW + 4;
        if (tool.type() == MarkerType.NUMBER) f.number("next", t("home.next_number"), app.nextNumber(), 1, Marker.MAX_NUMBER, v -> {
            app.setNextNumber(v);
            menu.changed();
        });

        f.heading(t("home.where"));
        f.choose("where", t("home.active"), "UI_PROFILES", app.containerName(), () -> menu.go("profiles"));
        int mine = 0, shown = 0;
        for (Marker m : ws().markers()) {
            if (m.profileId().equals(ws().activeProfile() == null ? null : ws().activeProfile().id())) mine++;
            if (ws().shown(m)) shown++;
        }
        f.text(t("home.counts", mine, ws().markers().size(), shown), ui.muted());

        f.heading(t("home.display"));
        f.toggle(t("home.enabled"), app.settings().enabled.get(), v -> {
            app.settings().enabled.set(v);
            menu.changed();
        });
        f.toggle(t("home.overlays"), !app.overlaysHidden(), v -> {
            app.setOverlaysHidden(!v);
            menu.changed();
        });
        f.toggle(t("home.recording"), app.recording(), v -> {
            app.setRecording(v);
            menu.changed();
        });
        f.gap(3);
        f.buttons(f.button("UI_UNDO", t("undo"), app::undo).enabled(ws().canUndo()),
                f.button("UI_REDO", t("redo"), app::redo).enabled(ws().canRedo()),
                f.button("UI_TRASH", t("cleanup.open"), () -> menu.open(new Cleanup(menu))));
        endScroll();
    }

    /** Offers sets of markers to delete, each with its size. */
    static final class Cleanup extends Modal {
        Cleanup(MenuView menu) {
            super(menu, menu.app.tr("chalkline.ui.cleanup.title"), 270, 176);
        }

        @Override
        protected void build() {
            if (app.workspace() == null) return;
            int cy = paragraph(t("cleanup.text"), x + 6, y + 22, w - 12, ui.muted()) + 5;
            Collection<Marker> all = app.workspace().markers();
            java.util.UUID active = app.workspace().activeProfile() == null ? null : app.workspace().activeProfile().id();
            java.util.UUID group = app.workspace().activeGroup() == null ? null : app.workspace().activeGroup().id();
            cy = option(cy, "temporary", all.stream().filter(m -> m.expiry().temporary()).toList());
            cy = option(cy, "hidden", all.stream().filter(m -> !app.workspace().shown(m)).toList());
            if (group != null) cy = option(cy, "group", all.stream().filter(m -> group.equals(m.groupId())).toList());
            cy = option(cy, "profile", all.stream().filter(m -> m.profileId().equals(active)).toList());
            option(cy, "visible", all.stream().filter(m -> app.workspace().shown(m)).toList());
            int bw = Button.width(ui.c, null, t("cancel"));
            add(new Button(x + w - 6 - bw, y + h - Ui.ROW - 6, bw, null, t("cancel"), this::close)).id("cancel");
        }

        private int option(int cy, String key, List<Marker> found) {
            List<Marker> free = new ArrayList<>(found);
            free.removeIf(app.workspace()::locked);
            add(new Button(x + 6, cy, w - 12, null, t("cleanup." + key, free.size()), () -> menu.confirmDelete(free.size(), t("cleanup.title"), t("cleanup.confirm", free.size()), () -> {
                app.apply(dev.ander507.chalkline.app.Marking.delete("chalkline.edit.cleanup", app.workspace(), free));
                menu.notice(t("deleted", free.size()));
                close();
            })).kind(Button.Kind.DANGER)).id("clean." + key).enabled(!free.isEmpty());
            return cy + Ui.ROW + 3;
        }
    }
}
