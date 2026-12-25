package dev.ander507.chalkline.app;

import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.model.Entity;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.PracticeSession;
import dev.ander507.chalkline.model.Preset;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.RouteStyle;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.model.Waypoint;
import dev.ander507.chalkline.store.Palettes;
import dev.ander507.chalkline.store.Presets;
import dev.ander507.chalkline.store.Settings;
import dev.ander507.chalkline.store.WorkspaceStore;
import dev.ander507.chalkline.ui.Canvas;
import dev.ander507.chalkline.ui.Hud;
import dev.ander507.chalkline.ui.MenuView;
import dev.ander507.chalkline.ui.WheelView;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The mod itself, independent of loader and Minecraft version. Adapters create one and forward events to it. */
public final class Chalkline {
    private static final double POINT_LIFT = 0.08;
    private static final int CYAN = 0xFF35D5E8;

    private final Platform platform;
    private final Path root;
    private final Settings settings;
    private final Presets presets;
    private final Palettes palettes;
    private final WorkspaceStore store;
    private final Scene scene = new Scene();
    private final Runner runner = new Runner();
    private final Stopwatch stopwatch = new Stopwatch();
    private final Hud hud = new Hud(this);
    private final Waypoints waypoints = new Waypoints(this);

    private WorldId world;
    private WorkspaceStore.Info info;
    private Workspace workspace;
    private WorkspaceStore.LoadResult problem;

    private Preset tool;
    private int numberOverride;
    private boolean overlaysHidden;
    private boolean recording;
    private boolean profileAnnounced;

    private UUID route;
    private int routeInsert = -1;
    private UUID practice;

    private int savedRevision;
    private int seenRevision;
    private int quietTicks;
    private int ticks;
    private long lastBrushed;
    private int brushIdle;
    private Scene.Options sceneOptions;

    /** Loads the global configuration. Called once while the game starts. */
    public Chalkline(Platform platform) {
        this.platform = platform;
        root = platform.configDir().resolve("chalkline");
        settings = Settings.load(root, m -> platform.log(m, null));
        presets = new Presets(root, m -> platform.log(m, null));
        palettes = new Palettes(root, m -> platform.log(m, null));
        store = new WorkspaceStore(root, m -> platform.log(m, null));
        Preset p = settings.activePreset == null ? null : presets.find(settings.activePreset);
        tool = p != null ? p : presets.all().isEmpty() ? null : presets.all().get(0);
        if (tool == null) {
            presets.resetDefaults();
            tool = presets.all().get(0);
        }
    }

    // ---- World lifecycle ----

    /** After entering a world. */
    public void joined(WorldId world) {
        if (world.equals(this.world) && workspace != null) return;
        left();
        this.world = world;
        List<WorkspaceStore.Info> known = store.candidates(world.kind().name(), world.key(), world.label());
        openWorkspace(known.isEmpty() ? store.create(world.kind().name(), world.key(), world.label()) : known.get(0));
        if (known.size() > 1) say("chalkline.message.several_workspaces", info.name(), known.size());
    }

    /** Switches to another workspace, saving the current one first. */
    public void openWorkspace(WorkspaceStore.Info next) {
        closeWorkspace();
        info = next;
        store.touch(next.id());
        use(store.load(next.id()));
    }

    private void use(WorkspaceStore.LoadResult result) {
        boolean broken = result.status() == WorkspaceStore.Status.CORRUPT || result.status() == WorkspaceStore.Status.TOO_NEW;
        problem = broken ? result : null;
        workspace = broken ? null : new Workspace(result.snapshot());
        if (broken) {
            say("chalkline.message.load_failed", keyName(Action.MENU));
            return;
        }
        if (result.skipped() > 0) say("chalkline.message.load_partial", result.skipped());
        workspace.setHistoryLimit(settings.undoSteps.get());
        if (workspace.profiles().isEmpty()) {
            workspace.applySilently(Edit.create("chalkline.edit.add_profile", Profile.create(tr("chalkline.profile.default"), CYAN, now(), 0)));
        }
        savedRevision = seenRevision = workspace.revision();
        profileAnnounced = false;
        workspace.expire(now(), true); // Left over when the game did not close normally
    }

    /** Decides what happens to a workspace that could not be read. Null means start fresh; the old file is kept either way. */
    public void resolveProblem(Path backup) {
        if (problem != null) use(store.resolve(info.id(), backup));
    }

    private void closeWorkspace() {
        if (workspace != null) {
            runner.stop(workspace);
            workspace.expire(now(), true);
            save();
        }
        scene.close();
        waypoints.closed();
        workspace = null;
        problem = null;
        info = null;
        route = null;
        routeInsert = -1;
        practice = null;
        numberOverride = 0;
    }

    /** After leaving a world or losing the connection. Safe to call twice. */
    public void left() {
        closeWorkspace();
        world = null;
    }

    /** The game is closing; blocks until everything is saved. */
    public void shutdown() {
        left();
        settings.save();
        store.close();
    }

    private void save() {
        if (workspace == null || workspace.revision() == savedRevision) return;
        store.save(info.id(), workspace.snapshot());
        savedRevision = seenRevision = workspace.revision();
    }

    /** Every client tick, also in menus. */
    public void tick() {
        ticks++;
        hud.tick();
        if (brushIdle > 0 && --brushIdle == 0) lastBrushed = 0;
        if (workspace == null) return;
        if (ticks % 10 == 0) workspace.expire(now(), false);
        // Save once things have been quiet for a moment, but never fall more than ten times that behind
        if (workspace.revision() != savedRevision) {
            quietTicks = workspace.revision() == seenRevision ? quietTicks + 1 : 0;
            seenRevision = workspace.revision();
            int wait = settings.autosaveSeconds.get() * 20;
            if (quietTicks >= wait || ticks % (wait * 10) == 0) save();
        }
    }

    // ---- Keys ----

    /** A bound key was pressed while no screen was open. */
    public void press(Action action) {
        if (action == Action.MENU) {
            openMenu();
            return;
        }
        if (action.name().startsWith("WAYPOINT")) {
            if (ready()) waypoints.press(action);
            return;
        }
        if (action.name().startsWith("PRESET_")) {
            int slot = action.ordinal() - Action.PRESET_1.ordinal();
            if (slot < presets.wheel().size()) {
                Preset p = presets.find(presets.wheel().get(slot));
                if (p != null) select(p);
            }
            return;
        }
        switch (action) {
            case STOPWATCH -> stopwatch.toggle(System.nanoTime());
            case STOPWATCH_LAP -> stopwatch.lap(System.nanoTime());
            case STOPWATCH_RESET -> stopwatch.reset();
            case RECORDING -> {
                recording = !recording;
                say(recording ? "chalkline.message.recording_on" : "chalkline.message.recording_off");
            }
            case TOGGLE_OVERLAYS -> {
                overlaysHidden = !overlaysHidden;
                say(overlaysHidden ? "chalkline.message.overlays_off" : "chalkline.message.overlays_on");
            }
            case WHEEL -> platform.open(new WheelView(this));
            case FACE_MODE -> setType(tool.type() == MarkerType.FACE ? MarkerType.BLOCK : MarkerType.FACE);
            case POINT_MODE -> setType(tool.type() == MarkerType.POINT ? MarkerType.BLOCK : MarkerType.POINT);
            case NEXT_TYPE -> cycleType(1);
            case PREVIOUS_TYPE -> cycleType(-1);
            default -> {
                if (ready()) pressInWorld(action);
            }
        }
    }

    private void pressInWorld(Action action) {
        switch (action) {
            case MARK -> mark();
            case PICK_STYLE -> {
                Marker m = targeted();
                if (m == null) deny("chalkline.message.no_marker");
                else pickStyle(m);
            }
            case EDIT_MARKER -> {
                Marker m = targeted();
                if (m == null) deny("chalkline.message.no_marker");
                else platform.open(MenuView.editing(this, m));
            }
            case UNDO -> undo();
            case REDO -> redo();
            case ROUTE_POINT -> {
                if (route == null) startRoute();
                addRoutePoint();
            }
            case ROUTE_FINISH -> finishRoute();
            case SEQUENCE_NEXT, SEQUENCE_PREVIOUS -> {
                if (runner.current(workspace) == null) deny("chalkline.message.no_sequence");
                else runner.move(workspace, action == Action.SEQUENCE_NEXT ? 1 : -1);
            }
            case SEQUENCE_RESTART -> runner.restart(workspace);
            case SEQUENCE_PAUSE -> runner.togglePause(workspace);
            case SEQUENCE_HUD -> runner.toggleHud();
            case NEXT_PROFILE -> nextProfile();
            case PRACTICE_SUCCESS -> recordAttempt(true);
            case PRACTICE_FAIL -> recordAttempt(false);
            default -> { }
        }
    }

    /** Every tick while a {@link Action#held()} key is down and no screen is open. */
    public void hold(Action action) {
        if (action != Action.BRUSH || workspace == null || !settings.enabled.get()) return;
        brushIdle = 3;
        Hit hit = platform.target(settings.reach.get());
        if (hit == null) return;
        long block = hit.x() * 31L * 31 * 31 + hit.y() * 961L + hit.z() * 31L + hit.face().ordinal() + 1;
        if (block == lastBrushed) return;
        lastBrushed = block;
        if (!canMark()) return;
        Marker old = Marking.existing(workspace, workspace.activeProfile().id(), tool.type(), hit);
        if (old == null) place(hit);
        else if (!old.style().equals(tool.style()) && !workspace.locked(old)) {
            apply(Edit.update("chalkline.edit.style", old, old.withStyle(tool.style())));
            sound(Platform.Sound.PLACE);
        }
    }

    // ---- Marking ----

    private boolean ready() {
        if (!settings.enabled.get()) {
            deny("chalkline.message.disabled");
            return false;
        }
        if (problem != null) {
            deny("chalkline.message.load_failed", keyName(Action.MENU));
            return false;
        }
        return workspace != null;
    }

    private boolean canMark() {
        Profile p = workspace.activeProfile();
        Group g = workspace.activeGroup();
        if (p == null) deny("chalkline.message.no_profile");
        else if (!p.visible()) deny("chalkline.message.profile_hidden", p.name());
        else if (g != null && !g.visible()) deny("chalkline.message.profile_hidden", g.name());
        else if (workspace.lockedContainer(p.id(), g == null ? null : g.id())) deny("chalkline.message.profile_locked", p.name());
        else return true;
        return false;
    }

    private void mark() {
        if (route != null) {
            addRoutePoint();
            return;
        }
        Hit hit = platform.target(settings.reach.get());
        if (hit == null) {
            deny("chalkline.message.no_target");
            return;
        }
        if (!canMark()) return;
        Marker old = Marking.existing(workspace, workspace.activeProfile().id(), tool.type(), hit);
        if (old == null) {
            place(hit);
            return;
        }
        if (workspace.locked(old)) {
            deny("chalkline.message.marker_locked");
            return;
        }
        apply(Marking.delete("chalkline.edit.remove_marker", workspace, List.of(old)));
        sound(Platform.Sound.REMOVE);
    }

    private void place(Hit hit) {
        if (!Marker.validPosition(hit.x(), hit.y(), hit.z())) return;
        int number = numberOverride > 0 ? numberOverride : settings.autoNumber.get() ? Marking.nextNumber(workspace) : 1;
        if (tool.type() == MarkerType.NUMBER && numberOverride > 0 && settings.autoNumber.get()) numberOverride = Math.min(numberOverride + 1, Marker.MAX_NUMBER);
        apply(Edit.create("chalkline.edit.add_marker", Marking.create(workspace, tool, hit, number, settings.pointSnap.get().steps, now())));
        sound(Platform.Sound.PLACE);
        settings.onboardingDone = true;
        if (overlaysHidden || recording) say("chalkline.message.placed_hidden");
        else if (!profileAnnounced && settings.switchProfileWarning.get()) say("chalkline.message.marking_in", containerName());
        profileAnnounced = true;
    }

    /** "Main base" or "Main base / Danger". */
    public String containerName() {
        if (workspace == null || workspace.activeProfile() == null) return "";
        Group g = workspace.activeGroup();
        return g == null ? workspace.activeProfile().name() : workspace.activeProfile().name() + " / " + g.name();
    }

    public Marker targeted() {
        Hit hit = workspace == null ? null : platform.target(settings.reach.get());
        return hit == null ? null : Marking.targeted(workspace, hit);
    }

    // ---- Tool ----

    public Preset tool() {
        return tool;
    }

    public void select(Preset p) {
        tool = p;
        settings.activePreset = p.id();
        numberOverride = 0;
        hud.toolChanged();
    }

    public void setType(MarkerType type) {
        tool = tool.withType(type);
        hud.toolChanged();
    }

    private void cycleType(int direction) {
        MarkerType[] all = MarkerType.values();
        setType(all[Math.floorMod(tool.type().ordinal() + direction, all.length)]);
    }

    public void pickStyle(Marker m) {
        tool = new Preset(UUID.randomUUID(), "@chalkline.preset.picked", m.type(), m.style(), m.label(), 0);
        hud.toolChanged();
        sound(Platform.Sound.CLICK);
    }

    /** Next number to place, or 0 to continue after the highest one. */
    public void setNextNumber(int n) {
        numberOverride = n;
    }

    public int nextNumber() {
        return numberOverride > 0 ? numberOverride : workspace == null || workspace.activeProfile() == null ? 1 : Marking.nextNumber(workspace);
    }

    public String presetName(Preset p) {
        return p.name().startsWith("@") ? tr(p.name().substring(1)) : p.name();
    }

    // ---- Routes ----

    public void startRoute() {
        if (workspace == null || !canMark()) return;
        Hit at = platform.playerPosition();
        if (at == null) return;
        Group g = workspace.activeGroup();
        Route r = new Route(UUID.randomUUID(), workspace.activeProfile().id(), g == null ? null : g.id(), at.dimension(),
                tr("chalkline.route.default", workspace.routes().size() + 1), List.of(), CYAN, 2, RouteStyle.CHEVRONS, false, false, false, true, false, now());
        apply(Edit.create("chalkline.edit.add_route", r));
        continueRoute(r, -1);
    }

    /** @param insert index new points go to, or -1 to add at the end */
    public void continueRoute(Route r, int insert) {
        route = r.id();
        routeInsert = insert;
        say("chalkline.message.route_started", keyName(Action.MARK));
    }

    /** The route that new points go to, or null. */
    public Route recordingRoute() {
        Route r = workspace == null ? null : workspace.route(route);
        if (r == null) route = null;
        return r;
    }

    private void addRoutePoint() {
        Route r = recordingRoute();
        if (r == null) return;
        Hit hit = platform.target(settings.reach.get());
        if (hit == null) {
            deny("chalkline.message.no_target");
            return;
        }
        if (workspace.locked(r)) {
            deny("chalkline.message.marker_locked");
            return;
        }
        if (!hit.dimension().equals(r.dimension())) {
            deny("chalkline.message.route_dimension");
            return;
        }
        Route.Point p = new Route.Point(hit.hx() + hit.face().dx * POINT_LIFT, hit.hy() + hit.face().dy * POINT_LIFT, hit.hz() + hit.face().dz * POINT_LIFT, "");
        int at = routeInsert < 0 ? r.points().size() : Math.min(routeInsert, r.points().size());
        if (at > 0) {
            Route.Point last = r.points().get(at - 1);
            double dx = last.x() - p.x(), dy = last.y() - p.y(), dz = last.z() - p.z(), sq = dx * dx + dy * dy + dz * dz;
            if (sq < 0.09) { // Pressing the last point again ends the route
                finishRoute();
                return;
            }
            if (sq > 256 * 256) {
                deny("chalkline.message.route_far");
                return;
            }
        }
        if (r.points().size() >= Route.MAX_POINTS) {
            deny("chalkline.message.route_full");
            return;
        }
        apply(Edit.update("chalkline.edit.route_point", r, r.withPoint(at, p)));
        if (routeInsert >= 0) routeInsert = at + 1;
        sound(Platform.Sound.PLACE);
    }

    public void finishRoute() {
        Route r = recordingRoute();
        route = null;
        routeInsert = -1;
        if (r == null) return;
        if (r.points().size() < 2) {
            workspace.applySilently(new Edit("chalkline.edit.remove_route", List.of(new Change(r, null))));
            say("chalkline.message.route_dropped");
        } else {
            say("chalkline.message.route_finished", r.name(), r.points().size());
        }
    }

    // ---- Practice ----

    public void practice(PracticeSession s) {
        practice = s == null ? null : s.id();
    }

    public PracticeSession practice() {
        return workspace == null ? null : workspace.session(practice);
    }

    /** Uses the stopwatch as the attempt's time when it has been started, and resets it for the next attempt. */
    public void recordAttempt(boolean success) {
        PracticeSession s = practice();
        if (s == null) {
            deny("chalkline.message.no_practice");
            return;
        }
        if (s.attempts().size() >= PracticeSession.MAX_ATTEMPTS) return;
        long millis = stopwatch.used() ? stopwatch.millis(System.nanoTime()) : 0;
        PracticeSession n = s.withAttempt(new PracticeSession.Attempt(success, millis, now()));
        apply(Edit.update("chalkline.edit.attempt", s, n));
        stopwatch.reset();
        PracticeSession.Stats st = n.stats();
        say(success ? "chalkline.message.attempt_success" : "chalkline.message.attempt_fail", st.successes(), st.total(), Math.round(st.successRate() * 100));
    }

    // ---- Editing ----

    /** Applies an undoable edit and updates the modification date of the profiles it touched. */
    public void apply(Edit edit) {
        if (workspace == null || edit == null || edit.changes().isEmpty()) return;
        workspace.apply(edit);
        Set<UUID> touched = new HashSet<>();
        for (Change c : edit.changes()) {
            Entity e = c.after() != null ? c.after() : c.before();
            switch (e) {
                case Marker m -> touched.add(m.profileId());
                case Route r -> touched.add(r.profileId());
                case Group g -> touched.add(g.profileId());
                case Sequence s -> touched.add(s.profileId());
                case Profile p -> touched.add(p.id());
                case Waypoint w -> touched.add(w.profileId()); // May be null, which is no profile
                default -> { }
            }
        }
        List<Change> dates = new ArrayList<>();
        for (UUID id : touched) {
            Profile p = id == null ? null : workspace.profile(id);
            if (p != null) dates.add(new Change(p, p.withModified(now())));
        }
        workspace.applySilently(new Edit("chalkline.edit.touch", dates));
    }

    public void undo() {
        Edit e = workspace == null ? null : workspace.undo();
        if (e == null) deny("chalkline.message.nothing_undo");
        else say("chalkline.message.undone", tr(e.nameKey()));
    }

    public void redo() {
        Edit e = workspace == null ? null : workspace.redo();
        if (e == null) deny("chalkline.message.nothing_redo");
        else say("chalkline.message.redone", tr(e.nameKey()));
    }

    public void activate(Profile p, Group g) {
        workspace.setActive(p.id(), g == null ? null : g.id());
        numberOverride = 0;
        profileAnnounced = false;
        hud.toolChanged();
    }

    private void nextProfile() {
        List<Profile> all = new ArrayList<>(workspace.profiles());
        if (all.size() < 2) {
            deny("chalkline.message.one_profile");
            return;
        }
        activate(all.get((all.indexOf(workspace.activeProfile()) + 1) % all.size()), null);
        say("chalkline.message.marking_in", containerName());
    }

    // ---- Drawing ----

    /** Every frame before the world is drawn. Fills {@link #scene()}. See {@link Scene#update}. */
    public void prepareFrame(String dimension, double x, double y, double z, double dx, double dy, double dz, double halfAngle, Scene.Uploader uploader) {
        Settings s = settings;
        boolean on = s.enabled.get() && !overlaysHidden && !recording;
        boolean strong = s.highContrast.get();
        // Compared by value in Scene, so building it every frame does not cause rebuilds
        Scene.Options o = new Scene.Options(s.joinMarks.get(), s.blockGrid.get(), s.fillOpacity.get().floatValue(), s.symbolSize.get().floatValue(),
                on, s.renderDistance.get(), s.fadeStart.get(), strong ? Math.max(1.5, s.lineWidth.get()) : s.lineWidth.get(), strong || s.contrastBorder.get(),
                s.symbolRange.get().floatValue(), s.labels.get(), s.labelDistance.get(), s.labelScale.get().floatValue(), s.labelsOnlyLookedAt.get(), s.reducedMotion.get());
        if (!o.equals(sceneOptions)) sceneOptions = o;
        Workspace ws = workspace;
        scene.update(ws, dimension, sceneOptions, m -> runner.emphasis(ws, m), x, y, z, dx, dy, dz, halfAngle, uploader);
    }

    public Scene scene() {
        return scene;
    }

    /** Every frame while the HUD is visible, also under open screens. */
    public void renderHud(Canvas c, int width, int height) {
        if (!recording && settings.enabled.get()) hud.render(c, width, height);
    }

    // ---- Interface ----

    /** Opens the main menu, for Mod Menu and NeoForge's config button. May be called without a world. */
    public void openMenu() {
        platform.open(new MenuView(this));
    }

    public String tr(String key, Object... args) {
        return platform.translate(key, args);
    }

    public String keyName(Action a) {
        String s = platform.keyName(a);
        return s.isEmpty() ? tr("chalkline.key.unbound") : s;
    }

    public void say(String key, Object... args) {
        platform.overlay(tr(key, args));
    }

    void deny(String key, Object... args) {
        say(key, args);
        sound(Platform.Sound.DENY);
    }

    public void sound(Platform.Sound s) {
        if (settings.sounds.get()) platform.play(s);
    }

    public static long now() {
        return System.currentTimeMillis();
    }

    // ---- Access for the interface ----

    public Platform platform() {
        return platform;
    }

    public Path root() {
        return root;
    }

    public Settings settings() {
        return settings;
    }

    public Presets presets() {
        return presets;
    }

    public Palettes palettes() {
        return palettes;
    }

    public WorkspaceStore store() {
        return store;
    }

    /** Null outside a world and while {@link #problem()} is set. */
    public Workspace workspace() {
        return workspace;
    }

    public WorkspaceStore.Info workspaceInfo() {
        return info;
    }

    public void renameWorkspace(String name) {
        store.rename(info.id(), name);
        for (WorkspaceStore.Info i : store.all()) if (i.id().equals(info.id())) info = i;
    }

    /** Applies settings that are not simply read when needed. */
    public void settingsChanged() {
        settings.save();
        if (workspace != null) workspace.setHistoryLimit(settings.undoSteps.get());
    }

    public WorkspaceStore.LoadResult problem() {
        return problem;
    }

    public WorldId world() {
        return world;
    }

    public Waypoints waypoints() {
        return waypoints;
    }

    public Runner runner() {
        return runner;
    }

    public Stopwatch stopwatch() {
        return stopwatch;
    }

    public boolean overlaysHidden() {
        return overlaysHidden;
    }

    public void setOverlaysHidden(boolean v) {
        overlaysHidden = v;
    }

    public boolean recording() {
        return recording;
    }

    public void setRecording(boolean v) {
        recording = v;
    }
}
