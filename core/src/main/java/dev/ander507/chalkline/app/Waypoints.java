package dev.ander507.chalkline.app;

import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.geom.WaypointLayer;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.Waypoint;
import dev.ander507.chalkline.store.Settings;
import dev.ander507.chalkline.ui.MenuView;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;

/** Everything the player can do with waypoints. They only ever come from the player: nothing here looks at the world by itself. */
public final class Waypoints {
    /** How far away a visible block can be picked as the place for a new waypoint. */
    public static final double REACH = 64;
    private static final int CYAN = 0xFF35D5E8;

    private final Chalkline app;
    private final WaypointLayer layer = new WaypointLayer();
    private UUID selected;
    private boolean hidden;

    Waypoints(Chalkline app) {
        this.app = app;
    }

    public WaypointLayer layer() {
        return layer;
    }

    public boolean on() {
        return app.settings().enabled.get() && app.settings().waypoints.get();
    }

    public boolean hidden() {
        return hidden;
    }

    public void setHidden(boolean v) {
        hidden = v;
    }

    /** The one the keys act on: last created, or last picked in the manager. */
    public Waypoint selected() {
        Workspace ws = app.workspace();
        return ws == null ? null : ws.waypoint(selected);
    }

    public void select(Waypoint w) {
        selected = w == null ? null : w.id();
    }

    void closed() {
        selected = null;
        layer.clear();
    }

    // ---- Keys ----

    void press(Action action) {
        if (!on()) {
            app.deny("chalkline.message.waypoints_off");
            return;
        }
        switch (action) {
            case WAYPOINT_QUICK -> {
                Waypoint w = create(app.platform().playerPosition(), "");
                if (w != null) app.say(app.recording() || hidden ? "chalkline.message.waypoint_added_hidden" : "chalkline.message.waypoint_added", w.name());
            }
            case WAYPOINT_EDITOR -> app.platform().open(MenuView.newWaypoint(app, app.platform().target(REACH)));
            case WAYPOINT_MANAGER -> app.platform().open(MenuView.waypoints(app));
            case WAYPOINTS_TOGGLE -> {
                hidden = !hidden;
                app.say(hidden ? "chalkline.message.waypoints_hidden" : "chalkline.message.waypoints_shown");
            }
            case WAYPOINT_SELECTED_TOGGLE -> {
                Waypoint w = selected();
                if (w == null) app.deny("chalkline.message.no_waypoint");
                else if (change("visibility", w.id(), o -> o.withVisible(!o.visible()))) {
                    app.say(w.visible() ? "chalkline.message.waypoint_hidden" : "chalkline.message.waypoint_shown", w.name());
                }
            }
            case WAYPOINT_SELECTED_DELETE -> {
                Waypoint w = selected();
                if (w == null) app.deny("chalkline.message.no_waypoint");
                else app.platform().open(MenuView.deletingWaypoint(app, w));
            }
            default -> { }
        }
    }

    // ---- Editing ----

    /** Saves a waypoint at a position, normally the player's or a targeted block. Null when there is none. */
    public Waypoint create(Hit at, String name) {
        Workspace ws = app.workspace();
        if (ws == null || at == null || !Marker.validPosition(at.x(), at.y(), at.z())) return null;
        String called = name.isBlank() ? app.tr("chalkline.waypoint.default", ws.waypoints().size() + 1) : name;
        Waypoint w = new Waypoint(UUID.randomUUID(), null, "", Waypoint.Category.PLACE, called, "", at.dimension(), at.x(), at.y(), at.z(),
                CYAN, Symbol.PIN, true, Waypoint.Detail.DEFAULT, 0, Expiry.NEVER, Chalkline.now());
        return add(w);
    }

    public Waypoint add(Waypoint w) {
        app.apply(Edit.create("chalkline.edit.add_waypoint", w));
        selected = w.id();
        app.sound(Platform.Sound.PLACE);
        return w;
    }

    /** Works on the current state, so a late commit never writes back an outdated copy. Returns whether something changed. */
    public boolean change(String key, UUID id, UnaryOperator<Waypoint> op) {
        Waypoint w = app.workspace() == null ? null : app.workspace().waypoint(id);
        if (w == null) return false;
        return change(key, List.of(w), op);
    }

    public boolean change(String key, Collection<Waypoint> all, UnaryOperator<Waypoint> op) {
        List<Change> changes = new ArrayList<>();
        boolean locked = false;
        for (Waypoint w : all) {
            Waypoint n = op.apply(w);
            if (n == null || n.equals(w)) continue;
            if (app.workspace().locked(w) || app.workspace().locked(n)) locked = true;
            else changes.add(new Change(w, n));
        }
        if (locked) app.say("chalkline.message.waypoint_locked");
        app.apply(new Edit("chalkline.edit." + key, changes));
        return !changes.isEmpty();
    }

    /** Folder names in use, in alphabetical order. */
    public List<String> folders() {
        return app.workspace().waypoints().stream().map(Waypoint::folder).filter(s -> !s.isEmpty()).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
    }

    /** Blocks from the player, or infinity in another dimension. */
    public static double distance(Waypoint w, Hit from) {
        if (from == null || !w.dimension().equals(from.dimension())) return Double.POSITIVE_INFINITY;
        double dx = w.x() - from.x(), dy = w.y() - from.y(), dz = w.z() - from.z();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public String profileName(Waypoint w) {
        Profile p = w.profileId() == null ? null : app.workspace().profile(w.profileId());
        return p == null ? app.tr("chalkline.waypoint.no_profile") : p.name();
    }

    // ---- Drawing ----

    /** Every frame, next to {@link Chalkline#prepareFrame}. */
    public void prepare(String dimension, WaypointLayer.Camera camera, ToIntFunction<String> measure) {
        Settings s = app.settings();
        WaypointLayer.Parts parts = switch (s.waypointLabel.get()) {
            case COMPACT -> WaypointLayer.Parts.COMPACT;
            case STANDARD -> WaypointLayer.Parts.STANDARD;
            case DETAILED -> WaypointLayer.Parts.DETAILED;
            case CUSTOM -> new WaypointLayer.Parts(s.waypointIcon.get(), s.waypointName.get(), s.waypointDistance.get(), s.waypointCoordinates.get());
        };
        boolean strong = s.highContrast.get();
        WaypointLayer.Options o = new WaypointLayer.Options(on() && !hidden && !app.overlaysHidden() && !app.recording(), parts,
                s.waypointRange.get(), s.waypointFade.get(), s.waypointLimit.get(), s.waypointScale.get(),
                strong ? Math.max(0.85, s.waypointBackground.get()) : s.waypointBackground.get(), s.waypointShadow.get(), !s.hideCoordinates.get());
        layer.update(app.workspace(), Objects.requireNonNullElse(dimension, ""), o, selected, camera, measure);
    }
}
