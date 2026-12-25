package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Hit;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.Preset;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.model.Text;
import dev.ander507.chalkline.model.Waypoint;
import dev.ander507.chalkline.store.Exchange;
import dev.ander507.chalkline.store.ExchangeException;
import dev.ander507.chalkline.store.Palettes;
import dev.ander507.chalkline.store.SafeFiles;
import dev.ander507.chalkline.store.WorkspaceStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Export, import, and which saved data belongs to this world. */
final class TransferPage extends Page {
    private enum Tab { EXPORT, IMPORT, STORAGE }

    private Tab tab = Tab.EXPORT;

    // Export
    private final Set<UUID> profiles = new LinkedHashSet<>();
    private boolean markers = true, routes = true, sequences = true, waypoints = true, unfiled, presets, palettes, relative, texts = true, prepared;
    /** When not empty, exactly these waypoints and nothing else. */
    private final Set<UUID> only = new LinkedHashSet<>();
    private String fileName = "";

    // Import
    private Path file;
    private Exchange.Preview preview;
    private String error = "";
    private boolean into, mirrorX, mirrorZ, withPresets = true;
    private int turns, dx, dy, dz;
    private Exchange.Duplicates duplicates = Exchange.Duplicates.SKIP;

    TransferPage(MenuView menu) {
        super(menu);
    }

    @Override
    boolean needsWorld() {
        return true;
    }

    void exportProfile(UUID id) {
        prepare();
        tab = Tab.EXPORT;
        only.clear();
        profiles.clear();
        profiles.add(id);
        fileName = ws().profile(id).name();
    }

    void exportWaypoints(Set<UUID> ids) {
        prepare();
        tab = Tab.EXPORT;
        only.clear();
        only.addAll(ids);
        fileName = t("nav.waypoints");
    }

    private Path folder() {
        return app.root().resolve("exports");
    }

    private void prepare() {
        if (prepared) return;
        prepared = true;
        relative = app.settings().relativeExportDefault.get();
        if (ws().activeProfile() != null) {
            profiles.add(ws().activeProfile().id());
            fileName = ws().activeProfile().name();
        }
    }

    @Override
    protected void content() {
        prepare();
        int tx = x;
        for (Tab v : Tab.values()) {
            String s = t("transfer." + key(v));
            int bw = Button.width(ui.c, null, s);
            add(new Button(tx, y, bw, null, s, () -> {
                tab = v;
                menu.changed();
            }).on(v == tab)).id("tab" + v);
            tx += bw + 3;
        }
        beginScroll("transfer" + tab, x, y + 20, w, h - 20);
        Form f = new Form(this, x + 1, y + 21, Math.min(w - 8, 360));
        switch (tab) {
            case EXPORT -> export(f);
            case IMPORT -> imports(f);
            case STORAGE -> storage(f);
        }
        endScroll();
    }

    private void flip(Runnable r) {
        r.run();
        menu.changed();
    }

    // ---- Export ----

    private void export(Form f) {
        f.heading(t("export.what"));
        if (!only.isEmpty()) {
            f.text(t("export.only_waypoints", only.size()), Ui.SOFT);
            f.buttons(f.button(null, t("export.choose_other"), () -> flip(only::clear)));
        } else {
            contents(f);
        }
        f.heading(t("export.positions"));
        f.toggle(t("export.relative"), relative, v -> flip(() -> relative = v));
        f.text(t(relative ? "export.relative_text" : "export.absolute_text"), relative ? ui.muted() : 0xFFFBBF24);
        f.field("file", t("export.file"), fileName, Text.NAME, s -> fileName = s);
        Exchange.Content c = selection();
        f.text(t("export.summary", c.markers().size(), c.routes().size(), c.sequences().size(), c.waypoints().size()), ui.muted());
        boolean any = !c.waypoints().isEmpty() || !c.profiles().isEmpty() || !c.presets().isEmpty() || !c.palettes().isEmpty();
        f.buttons(f.button("UI_TRANSFER", t("export"), () -> {
                    if (!relative && app.settings().exportCoordinatesWarning.get() && !(c.markers().isEmpty() && c.routes().isEmpty() && c.waypoints().isEmpty())) {
                        menu.open(new Modal.Confirm(menu, t("export.warning_title"), t("export.warning_text"), t("export"), false, this::write));
                    } else {
                        write();
                    }
                }).kind(Button.Kind.PRIMARY).enabled(any),
                f.button("UI_LINK", t("transfer.folder"), this::openFolder));
        f.text(t("export.privacy"), Ui.FAINT);
    }

    private void contents(Form f) {
        for (Profile p : ws().profiles()) f.toggle(p.name(), profiles.contains(p.id()), v -> flip(() -> {
            if (v) profiles.add(p.id());
            else profiles.remove(p.id());
        }));
        f.gap(4);
        f.toggle(t("export.markers"), markers, v -> flip(() -> markers = v));
        f.toggle(t("export.routes"), routes, v -> flip(() -> routes = v));
        f.toggle(t("export.sequences"), sequences, v -> flip(() -> sequences = v));
        f.toggle(t("export.waypoints"), waypoints, v -> flip(() -> waypoints = v));
        f.toggle(t("export.unfiled"), unfiled, v -> flip(() -> unfiled = v));
        f.toggle(t("export.presets"), presets, v -> flip(() -> presets = v));
        f.toggle(t("export.palettes"), palettes, v -> flip(() -> palettes = v));
        f.toggle(t("export.texts"), texts, v -> flip(() -> texts = v));
    }

    private Exchange.Content selection() {
        if (!only.isEmpty()) {
            List<Waypoint> chosen = ws().waypoints().stream().filter(p -> only.contains(p.id())).toList();
            return new Exchange.Content(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), chosen);
        }
        List<Profile> ps = ws().profiles().stream().filter(p -> profiles.contains(p.id())).toList();
        List<Group> gs = ws().groups().stream().filter(g -> profiles.contains(g.profileId())).toList();
        List<Marker> ms = !markers ? List.of() : ws().markers().stream().filter(m -> profiles.contains(m.profileId())).toList();
        List<Route> rs = !routes ? List.of() : ws().routes().stream().filter(r -> profiles.contains(r.profileId())).toList();
        List<Sequence> ss = !sequences ? List.of() : ws().sequences().stream().filter(s -> profiles.contains(s.profileId())).toList();
        List<Palettes.Palette> pal = !palettes ? List.of() : app.palettes().all().stream().filter(p -> !app.palettes().builtIn(p.name())).toList();
        return new Exchange.Content(ps, gs, ms, rs, ss, presets ? app.presets().all() : List.of(), pal,
                ws().waypoints().stream().filter(p -> p.profileId() == null ? unfiled : waypoints && profiles.contains(p.profileId())).toList());
    }

    private void write() {
        Exchange.Content c = selection();
        int ox = 0, oy = 0, oz = 0;
        if (relative) { // The lowest corner of everything becomes 0 0 0
            ox = oy = oz = Integer.MAX_VALUE;
            for (Marker m : c.markers()) {
                ox = Math.min(ox, m.x());
                oy = Math.min(oy, m.y());
                oz = Math.min(oz, m.z());
            }
            for (Route r : c.routes()) for (Route.Point p : r.points()) {
                ox = Math.min(ox, (int) Math.floor(p.x()));
                oy = Math.min(oy, (int) Math.floor(p.y()));
                oz = Math.min(oz, (int) Math.floor(p.z()));
            }
            for (Waypoint p : c.waypoints()) {
                ox = Math.min(ox, p.x());
                oy = Math.min(oy, p.y());
                oz = Math.min(oz, p.z());
            }
            if (ox == Integer.MAX_VALUE) ox = oy = oz = 0;
        }
        try {
            Files.createDirectories(folder());
            String base = Exchange.safeFileName(fileName.isBlank() ? "chalkline" : fileName);
            Path to = folder().resolve(base + ".chalkline");
            for (int i = 2; Files.exists(to); i++) to = folder().resolve(base + " " + i + ".chalkline");
            Exchange.ExportOptions o = new Exchange.ExportOptions(relative, ox, oy, oz, texts, texts);
            SafeFiles.writeAtomic(to, out -> Exchange.write(out, c, o));
            menu.notice(t("export.done", to.getFileName()));
        } catch (IOException e) {
            app.platform().log("Export failed", e);
            menu.notice(t("export.failed"));
        }
        menu.changed();
    }

    private void openFolder() {
        try {
            Files.createDirectories(folder());
            app.platform().openFolder(folder());
        } catch (IOException e) {
            app.platform().log("Could not create the export folder", e);
        }
    }

    // ---- Import ----

    private List<Path> files() {
        if (!Files.isDirectory(folder())) return List.of();
        try (Stream<Path> s = Files.list(folder())) {
            return s.filter(p -> p.getFileName().toString().endsWith(".chalkline")).sorted().limit(500).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private void imports(Form f) {
        f.text(t("import.text"), ui.muted());
        List<Path> files = files();
        add(new ListBox<>(f.x, f.y, f.w, 58, "files", files, 14, (u, p, rx, ry, rw, hovered) -> u.text(p.getFileName().toString(), rx, ry + 3, rw, Ui.SOFT))
                .empty(t("import.none")).selected(p -> p.equals(file)).onClick(c -> open(c.item())));
        f.y += 61;
        f.buttons(f.button("UI_LINK", t("transfer.folder"), this::openFolder), f.button("UI_REVERSE", t("import.refresh"), menu::changed));
        if (!error.isEmpty()) f.text(error, Ui.RED);
        if (preview == null) return;
        Exchange.Content c = preview.content();
        f.heading(t("import.contains"));
        f.text(t("import.summary", c.profiles().size(), c.groups().size(), c.markers().size(), c.routes().size(), c.sequences().size(), c.presets().size(), c.palettes().size(), c.waypoints().size()), Ui.SOFT);
        boolean placed = !c.markers().isEmpty() || !c.routes().isEmpty() || !c.waypoints().isEmpty();
        if (placed) f.text(t("import.size", preview.max()[0] - preview.min()[0] + 1, preview.max()[1] - preview.min()[1] + 1, preview.max()[2] - preview.min()[2] + 1,
                String.join(", ", preview.dimensions().stream().map(Page::shortDimension).toList())), Ui.SOFT);
        if (preview.skipped() > 0) f.text(t("import.skipped", preview.skipped()), 0xFFFBBF24);
        if (placed) {
            f.text(t(preview.relative() ? "import.relative" : "import.absolute"), ui.muted());
            f.heading(t("import.place"));
            f.number("dx", "X", dx, -30_000_000, 30_000_000, v -> flip(() -> dx = v));
            f.number("dy", "Y", dy, -4096, 4096, v -> flip(() -> dy = v));
            f.number("dz", "Z", dz, -30_000_000, 30_000_000, v -> flip(() -> dz = v));
            f.buttons(f.button("UI_TARGET", t("import.here"), () -> flip(this::here)));
            f.cycle("turns", t("import.rotate"), List.of(0, 1, 2, 3), turns, v -> v * 90 + "\u00B0", v -> flip(() -> turns = v));
            f.toggle(t("import.mirror_x"), mirrorX, v -> flip(() -> mirrorX = v));
            f.toggle(t("import.mirror_z"), mirrorZ, v -> flip(() -> mirrorZ = v));
        }
        if (!c.profiles().isEmpty()) {
            f.toggle(t("import.into", ws().activeProfile() == null ? "" : ws().activeProfile().name()), into, v -> flip(() -> into = v));
            if (into) f.cycle("dup", t("import.duplicates"), List.of(Exchange.Duplicates.values()), duplicates, v -> t("import.duplicates." + key(v)), v -> flip(() -> duplicates = v));
        }
        if (!c.presets().isEmpty() || !c.palettes().isEmpty()) f.toggle(t("import.presets"), withPresets, v -> flip(() -> withPresets = v));
        boolean blocked = into && ws().activeProfile() != null && ws().activeProfile().locked();
        if (blocked) f.text(t("target_locked"), Ui.RED);
        f.buttons(f.button("UI_DOWN", t("import"), this::run).kind(Button.Kind.PRIMARY).enabled(!blocked));
    }

    private void open(Path p) {
        file = p;
        error = "";
        preview = null;
        dx = dy = dz = turns = 0;
        mirrorX = mirrorZ = false;
        try {
            preview = Exchange.read(p);
            if (preview.relative()) here();
        } catch (ExchangeException e) {
            error = app.tr(e.key());
        }
        menu.changed();
    }

    private void here() {
        Hit at = app.platform().playerPosition();
        if (at == null) return;
        dx = at.x() - (preview.relative() ? 0 : preview.min()[0]);
        dy = at.y() - (preview.relative() ? 0 : preview.min()[1]);
        dz = at.z() - (preview.relative() ? 0 : preview.min()[2]);
    }

    private void run() {
        Exchange.Content c = preview.content();
        UUID target = into && ws().activeProfile() != null ? ws().activeProfile().id() : null;
        Edit e = Exchange.plan(preview, ws(), new Exchange.ImportOptions(target, dx, dy, dz, turns, mirrorX, mirrorZ, null, duplicates));
        app.apply(e);
        if (withPresets) {
            for (Preset p : c.presets()) {
                boolean known = false;
                for (Preset o : app.presets().all()) known |= o.withId(p.id()).equals(p);
                if (!known) app.presets().add(p.withId(UUID.randomUUID()));
            }
            Set<String> names = new HashSet<>();
            for (Palettes.Palette p : app.palettes().all()) names.add(p.name());
            for (Palettes.Palette p : c.palettes()) if (names.add(p.name())) app.palettes().add(p);
        }
        menu.notice(t("import.done", e.changes().size()));
        menu.changed();
    }

    // ---- Storage ----

    private void storage(Form f) {
        WorkspaceStore.Info info = app.workspaceInfo();
        f.heading(t("storage.this_world"));
        f.text(t("storage.text"), ui.muted());
        f.field("wname" + info.id(), t("name"), info.name(), Text.NAME, s -> {
            if (!s.isBlank()) app.renameWorkspace(s);
            menu.changed();
        });
        String kind = app.world().kind().name(), key = app.world().key();
        List<WorkspaceStore.Info> linked = app.store().candidates(kind, key, app.world().label());
        List<WorkspaceStore.Info> all = new ArrayList<>(app.store().all());
        add(new ListBox<>(f.x, f.y, f.w, 74, "workspaces", all, 18, (u, i, rx, ry, rw, hovered) -> {
            boolean open = app.workspaceInfo() != null && i.id().equals(app.workspaceInfo().id());
            boolean here = linked.stream().anyMatch(l -> l.id().equals(i.id()));
            u.icon(here ? "UI_LINK" : "UI_NOTES", rx, ry + 3, open ? Ui.CYAN : Ui.FAINT);
            u.text(i.name(), rx + 17, ry + 5, rw - 70, open ? Ui.TEXT : Ui.SOFT);
            u.text(t("storage.markers", i.markers()), rx + rw - 50, ry + 5, 50, u.muted());
        }).selected(i -> i.id().equals(info.id())).onClick(c -> {
            if (c.item().id().equals(info.id()) || !c.twice()) return;
            menu.open(new Modal.Confirm(menu, t("storage.switch"), t("storage.switch_text", c.item().name()), t("storage.switch"), false, () -> {
                app.store().link(c.item().id(), kind, key);
                app.openWorkspace(c.item());
            }));
        }));
        f.y += 77;
        f.text(t("storage.hint"), Ui.FAINT);
        f.buttons(f.button("UI_PLUS", t("storage.new"), () -> menu.open(new Modal.Prompt(menu, t("storage.new"), "", Text.NAME, t("create"), name ->
                        app.openWorkspace(app.store().create(kind, key, name))))).tip(t("storage.new.tooltip")),
                f.button("UI_LINK", t("transfer.data_folder"), () -> app.platform().openFolder(app.root())));
    }
}
