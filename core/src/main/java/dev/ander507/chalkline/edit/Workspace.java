package dev.ander507.chalkline.edit;

import dev.ander507.chalkline.model.Entity;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.Note;
import dev.ander507.chalkline.model.PracticeSession;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.model.Waypoint;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everything the user has stored for one world or server. All changes go through {@link #apply}, which keeps the
 * spatial index, undo history and dirty flag right. Client thread only; saving works on a {@link #snapshot()}.
 */
public final class Workspace {
    /** Undo is also bounded by total size, so a few huge imports cannot pin a lot of memory. */
    private static final int MAX_HISTORY_CHANGES = 300_000;

    /** Immutable copy handed to the save thread. Cheap: entities are immutable, only the lists are copied. */
    public record Snapshot(UUID activeProfile, UUID activeGroup, List<Profile> profiles, List<Group> groups, List<Marker> markers,
                           List<Route> routes, List<Sequence> sequences, List<Note> notes, List<PracticeSession> sessions, List<Waypoint> waypoints) {
        public static final Snapshot EMPTY = new Snapshot(null, null, List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    private final Map<UUID, Profile> profiles = new LinkedHashMap<>();
    private final Map<UUID, Group> groups = new LinkedHashMap<>();
    private final Map<UUID, Marker> markers = new LinkedHashMap<>();
    private final Map<UUID, Route> routes = new LinkedHashMap<>();
    private final Map<UUID, Sequence> sequences = new LinkedHashMap<>();
    private final Map<UUID, Note> notes = new LinkedHashMap<>();
    private final Map<UUID, PracticeSession> sessions = new LinkedHashMap<>();
    private final Map<UUID, Waypoint> waypoints = new LinkedHashMap<>();
    private final Map<UUID, Entity> temporary = new LinkedHashMap<>();
    private final Map<String, WorldIndex> dimensions = new HashMap<>();
    private final Map<String, WaypointIndex> places = new HashMap<>();
    private final Deque<Edit> undo = new ArrayDeque<>();
    private final Deque<Edit> redo = new ArrayDeque<>();

    private UUID activeProfile;
    private UUID activeGroup;
    private int historyLimit = 100;
    private int historyChanges;
    private int revision;

    public Workspace() { }

    public Workspace(Snapshot s) {
        load(s.profiles);
        load(s.groups);
        load(s.markers);
        load(s.routes);
        load(s.sequences);
        load(s.notes);
        load(s.waypoints);
        load(s.sessions);
        activeProfile = s.activeProfile;
        activeGroup = s.activeGroup;
        revision = 0;
    }

    /** Skips anything that points to a missing parent or repeats an id. */
    private void load(List<? extends Entity> list) {
        for (Entity e : list) {
            if (find(e.id()) == null && parentExists(e)) put(null, e);
        }
    }

    private boolean parentExists(Entity e) {
        return switch (e) {
            case Group g -> profiles.containsKey(g.profileId());
            case Marker m -> profiles.containsKey(m.profileId()) && groupFits(m.groupId(), m.profileId());
            case Route r -> profiles.containsKey(r.profileId()) && groupFits(r.groupId(), r.profileId());
            case Sequence s -> profiles.containsKey(s.profileId());
            default -> true;
        };
    }

    private boolean groupFits(UUID group, UUID profile) {
        if (group == null) return true;
        Group g = groups.get(group);
        return g != null && g.profileId().equals(profile);
    }

    public Snapshot snapshot() {
        return new Snapshot(activeProfile, activeGroup, List.copyOf(profiles.values()), List.copyOf(groups.values()), List.copyOf(markers.values()),
                List.copyOf(routes.values()), List.copyOf(sequences.values()), List.copyOf(notes.values()), List.copyOf(sessions.values()),
                List.copyOf(waypoints.values()));
    }

    // ---- Reading ----

    /** Goes up on every change. Compare against a remembered value to know whether to save or refresh. */
    public int revision() {
        return revision;
    }

    public Collection<Profile> profiles() {
        return Collections.unmodifiableCollection(profiles.values());
    }

    public Collection<Group> groups() {
        return Collections.unmodifiableCollection(groups.values());
    }

    public Collection<Marker> markers() {
        return Collections.unmodifiableCollection(markers.values());
    }

    public Collection<Route> routes() {
        return Collections.unmodifiableCollection(routes.values());
    }

    public Collection<Sequence> sequences() {
        return Collections.unmodifiableCollection(sequences.values());
    }

    public Collection<Note> notes() {
        return Collections.unmodifiableCollection(notes.values());
    }

    public Collection<PracticeSession> sessions() {
        return Collections.unmodifiableCollection(sessions.values());
    }

    public Collection<Waypoint> waypoints() {
        return Collections.unmodifiableCollection(waypoints.values());
    }

    public Profile profile(UUID id) {
        return profiles.get(id);
    }

    public Group group(UUID id) {
        return id == null ? null : groups.get(id);
    }

    public Marker marker(UUID id) {
        return id == null ? null : markers.get(id);
    }

    public Route route(UUID id) {
        return id == null ? null : routes.get(id);
    }

    public Sequence sequence(UUID id) {
        return id == null ? null : sequences.get(id);
    }

    public Note note(UUID id) {
        return id == null ? null : notes.get(id);
    }

    public PracticeSession session(UUID id) {
        return id == null ? null : sessions.get(id);
    }

    public Waypoint waypoint(UUID id) {
        return id == null ? null : waypoints.get(id);
    }

    private Entity find(UUID id) {
        for (Map<UUID, ? extends Entity> m : List.of(profiles, groups, markers, routes, sequences, notes, sessions, waypoints)) {
            Entity e = m.get(id);
            if (e != null) return e;
        }
        return null;
    }

    public List<Group> groupsOf(UUID profile) {
        List<Group> out = new ArrayList<>();
        for (Group g : groups.values()) if (g.profileId().equals(profile)) out.add(g);
        out.sort((a, b) -> Integer.compare(a.order(), b.order()));
        return out;
    }

    /** Null when nothing was ever marked in that dimension. */
    public WorldIndex index(String dimension) {
        return dimensions.get(dimension);
    }

    /** Null when no waypoint was ever saved in that dimension. */
    public WaypointIndex waypointIndex(String dimension) {
        return places.get(dimension);
    }

    public Profile activeProfile() {
        return activeProfile == null ? null : profiles.get(activeProfile);
    }

    public Group activeGroup() {
        Group g = group(activeGroup);
        return g != null && g.profileId().equals(activeProfile) ? g : null;
    }

    public void setActive(UUID profile, UUID group) {
        activeProfile = profile;
        activeGroup = group;
        revision++;
    }

    public boolean shown(Marker m) {
        return m.visible() && containerShown(m.profileId(), m.groupId());
    }

    public boolean shown(Route r) {
        return r.visible() && containerShown(r.profileId(), r.groupId());
    }

    public boolean shown(Waypoint w) {
        return w.visible() && (w.profileId() == null || containerShown(w.profileId(), null));
    }

    private boolean containerShown(UUID profile, UUID group) {
        Profile p = profiles.get(profile);
        if (p == null || !p.visible()) return false;
        Group g = group(group);
        return g == null || g.visible();
    }

    /** Locked itself, or inside a locked group or profile. */
    public boolean locked(Entity e) {
        return switch (e) {
            case Profile p -> p.locked();
            case Group g -> g.locked() || lockedContainer(g.profileId(), null);
            case Marker m -> m.locked() || lockedContainer(m.profileId(), m.groupId());
            case Route r -> r.locked() || lockedContainer(r.profileId(), r.groupId());
            case Sequence s -> lockedContainer(s.profileId(), null);
            case Waypoint w -> w.profileId() != null && lockedContainer(w.profileId(), null);
            default -> false;
        };
    }

    public boolean lockedContainer(UUID profile, UUID group) {
        Profile p = profiles.get(profile);
        Group g = group(group);
        return p != null && p.locked() || g != null && g.locked();
    }

    // ---- Changing ----

    /** Applies an edit and makes it undoable. Empty edits are ignored. */
    public void apply(Edit edit) {
        if (edit.changes().isEmpty()) return;
        run(edit);
        redo.clear();
        undo.push(edit);
        historyChanges = 0;
        for (Edit e : undo) historyChanges += e.changes().size();
        while (undo.size() > historyLimit || undo.size() > 1 && historyChanges > MAX_HISTORY_CHANGES) {
            historyChanges -= undo.removeLast().changes().size();
        }
    }

    /** Applies an edit that the user did not make, such as a marker expiring. Undo will not bring it back. */
    public void applySilently(Edit edit) {
        if (!edit.changes().isEmpty()) run(edit);
    }

    /** Returns the edit that was undone, or null. */
    public Edit undo() {
        return step(undo, redo);
    }

    public Edit redo() {
        return step(redo, undo);
    }

    private Edit step(Deque<Edit> from, Deque<Edit> to) {
        Edit e = from.poll();
        if (e == null) return null;
        run(from == undo ? e.inverse() : e);
        to.push(e);
        return e;
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void setHistoryLimit(int limit) {
        historyLimit = Math.max(1, limit);
        while (undo.size() > historyLimit) undo.removeLast();
        while (redo.size() > historyLimit) redo.removeLast();
    }

    private void run(Edit edit) {
        for (Change c : edit.changes()) put(c.before(), c.after());
        // Undoing the creation of a profile or group may leave the active one dangling
        if (activeProfile != null && !profiles.containsKey(activeProfile)) activeProfile = null;
        if (activeProfile == null && !profiles.isEmpty()) activeProfile = profiles.keySet().iterator().next();
        if (activeGroup() == null) activeGroup = null;
        revision++;
    }

    private void put(Entity before, Entity after) {
        Entity any = after != null ? after : before;
        switch (any) {
            case Profile p -> {
                Profile old = store(profiles, p.id(), (Profile) after);
                if (old != null && after != null && old.visible() != p.visible()) redraw(p.id(), null);
            }
            case Group g -> {
                Group old = store(groups, g.id(), (Group) after);
                if (old != null && after != null && old.visible() != g.visible()) redraw(g.profileId(), g.id());
            }
            case Marker m -> {
                Marker old = store(markers, m.id(), (Marker) after);
                if (old != null) index(old.dimension()).remove(old);
                temporary.remove(m.id());
                if (after != null) {
                    dimensions.computeIfAbsent(m.dimension(), k -> new WorldIndex()).add(m);
                    if (m.expiry().temporary()) temporary.put(m.id(), m);
                }
            }
            case Route r -> {
                Route old = store(routes, r.id(), (Route) after);
                if (old != null) index(old.dimension()).remove(old);
                if (after != null) dimensions.computeIfAbsent(r.dimension(), k -> new WorldIndex()).add(r);
            }
            case Sequence s -> store(sequences, s.id(), (Sequence) after);
            case Note n -> store(notes, n.id(), (Note) after);
            case Waypoint w -> {
                Waypoint old = store(waypoints, w.id(), (Waypoint) after);
                if (old != null) places.get(old.dimension()).remove(old);
                temporary.remove(w.id());
                if (after != null) {
                    places.computeIfAbsent(w.dimension(), k -> new WaypointIndex()).add(w);
                    if (w.expiry().temporary()) temporary.put(w.id(), w);
                }
            }
            case PracticeSession s -> store(sessions, s.id(), (PracticeSession) after);
        }
    }

    private static <T> T store(Map<UUID, T> map, UUID id, T value) {
        return value == null ? map.remove(id) : map.put(id, value);
    }

    private void redraw(UUID profile, UUID group) {
        for (Marker m : markers.values()) {
            if (m.profileId().equals(profile) && (group == null || group.equals(m.groupId()))) index(m.dimension()).redraw(m);
        }
        for (Route r : routes.values()) {
            if (r.profileId().equals(profile) && (group == null || group.equals(r.groupId()))) index(r.dimension()).redraw(r);
        }
    }

    /** Redraws one marker without changing it, for sequence highlighting. */
    public void redraw(Marker m) {
        if (m != null) index(m.dimension()).redraw(m);
    }

    /** Removes timed markers and waypoints that ran out and, when asked, those that only last until disconnect. Returns how many. */
    public int expire(long now, boolean disconnected) {
        if (temporary.isEmpty()) return 0;
        List<Change> gone = null;
        for (Entity e : temporary.values()) {
            Expiry expiry = e instanceof Marker m ? m.expiry() : ((Waypoint) e).expiry();
            if (expiry.expired(now) || disconnected && expiry.kind() == Expiry.Kind.DISCONNECT) {
                if (gone == null) gone = new ArrayList<>();
                gone.add(new Change(e, null));
            }
        }
        if (gone == null) return 0;
        applySilently(new Edit("chalkline.edit.expired", gone));
        return gone.size();
    }
}
