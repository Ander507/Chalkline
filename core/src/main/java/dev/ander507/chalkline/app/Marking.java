package dev.ander507.chalkline.app;

import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.WorldIndex;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Entity;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Preset;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.model.Waypoint;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Builds the edits behind every marking action. No state of its own and no user feedback, so it is easy to test. */
public final class Marking {
    /** How far from an existing point marker still counts as "that one", in blocks. */
    private static final double POINT_RADIUS = 0.12;

    private Marking() { }

    /** The marker of this type a press on {@code hit} would remove, looking only at the given profile. */
    public static Marker existing(Workspace ws, UUID profile, MarkerType type, Hit hit) {
        Marker best = null;
        double bestDistance = POINT_RADIUS * POINT_RADIUS;
        for (Marker m : at(ws, hit)) {
            if (!m.profileId().equals(profile) || m.type() != type) continue;
            if (type == MarkerType.BLOCK) return m;
            if (m.face() != hit.face()) continue;
            if (type != MarkerType.POINT) return m;
            double d = pointDistance(m, hit);
            if (d <= bestDistance) {
                bestDistance = d;
                best = m;
            }
        }
        return best;
    }

    /** The visible marker the player is most likely looking at, across all shown profiles; the active profile wins ties. */
    public static Marker targeted(Workspace ws, Hit hit) {
        Marker best = null;
        double bestScore = Double.MAX_VALUE;
        Profile active = ws.activeProfile();
        for (Marker m : at(ws, hit)) {
            if (!ws.shown(m)) continue;
            double score = switch (m.type()) {
                case POINT -> m.face() == hit.face() ? pointDistance(m, hit) : 100;
                case BLOCK -> 2;
                default -> m.face() == hit.face() ? 1 : 100;
            };
            if (active == null || !m.profileId().equals(active.id())) score += 10;
            if (score < bestScore && score < 50) {
                bestScore = score;
                best = m;
            }
        }
        return best;
    }

    private static List<Marker> at(Workspace ws, Hit hit) {
        WorldIndex index = ws.index(hit.dimension());
        return index == null ? List.of() : index.at(hit.x(), hit.y(), hit.z());
    }

    private static double pointDistance(Marker m, Hit hit) {
        double dx = m.x() + m.px() - hit.hx(), dy = m.y() + m.py() - hit.hy(), dz = m.z() + m.pz() - hit.hz();
        return dx * dx + dy * dy + dz * dz;
    }

    /** @param snap grid steps per block for point markers, 0 for none */
    public static Marker create(Workspace ws, Preset tool, Hit hit, int number, int snap, long now) {
        Profile p = ws.activeProfile();
        Group g = ws.activeGroup();
        float px = (float) (hit.hx() - hit.x()), py = (float) (hit.hy() - hit.y()), pz = (float) (hit.hz() - hit.z());
        if (snap > 0) {
            if (hit.face().dx == 0) px = Math.round(px * snap) / (float) snap;
            if (hit.face().dy == 0) py = Math.round(py * snap) / (float) snap;
            if (hit.face().dz == 0) pz = Math.round(pz * snap) / (float) snap;
        }
        return new Marker(UUID.randomUUID(), p.id(), g == null ? null : g.id(), tool.type(), hit.dimension(), hit.x(), hit.y(), hit.z(),
                hit.face(), px, py, pz, hit.box(), rotation(hit.face(), hit.yaw()), tool.style(), tool.label(), "",
                tool.type() == MarkerType.NUMBER ? number : 0, true, false, now, Expiry.in(tool.expirySeconds(), now));
    }

    /** Quarter turns that make a symbol on a floor or ceiling point away from the player. */
    static int rotation(Face face, float yaw) {
        if (face.dy == 0) return 0;
        int quarter = (int) Math.floor((yaw + 180 + 45) / 90.0) & 3; // 0 north, 1 east, 2 south, 3 west
        return face == Face.UP ? quarter : 2 - quarter & 3;
    }

    /** One past the highest number in use in the active group (or in the profile's ungrouped markers). */
    public static int nextNumber(Workspace ws) {
        int max = 0;
        for (Marker m : numbered(ws, ws.activeProfile().id(), ws.activeGroup() == null ? null : ws.activeGroup().id())) max = Math.max(max, m.number());
        return Math.min(max + 1, Marker.MAX_NUMBER);
    }

    /** Number markers of one group in counting order. */
    public static List<Marker> numbered(Workspace ws, UUID profile, UUID group) {
        List<Marker> out = new ArrayList<>();
        for (Marker m : ws.markers()) {
            if (m.type() == MarkerType.NUMBER && m.profileId().equals(profile) && java.util.Objects.equals(m.groupId(), group)) out.add(m);
        }
        out.sort(Comparator.comparingInt(Marker::number).thenComparingLong(Marker::created));
        return out;
    }

    /** Closes gaps: numbers the markers 'start', 'start'+1 ... in their current order. */
    public static Edit renumber(Workspace ws, UUID profile, UUID group, int start) {
        List<Change> changes = new ArrayList<>();
        int n = start;
        for (Marker m : numbered(ws, profile, group)) {
            if (m.number() != n && !ws.locked(m)) changes.add(new Change(m, m.withNumber(n)));
            n++;
        }
        return new Edit("chalkline.edit.renumber", changes);
    }

    /** Gives a marker a number. If that number is taken, it and everything after it move up by one. */
    public static Edit setNumber(Workspace ws, Marker marker, int number) {
        List<Change> changes = new ArrayList<>();
        int expect = number;
        for (Marker m : numbered(ws, marker.profileId(), marker.groupId())) {
            if (m.id().equals(marker.id()) || m.number() < expect) continue;
            if (m.number() > expect) break; // A gap absorbs the shift
            if (!ws.locked(m)) changes.add(new Change(m, m.withNumber(++expect)));
        }
        changes.add(new Change(marker, marker.withNumber(number)));
        return new Edit("chalkline.edit.renumber", changes);
    }

    /** Swaps a number marker with its neighbour in counting order. Returns null at either end. */
    public static Edit moveNumber(Workspace ws, Marker marker, int direction) {
        List<Marker> all = numbered(ws, marker.profileId(), marker.groupId());
        for (int i = 0; i < all.size(); i++) {
            if (!all.get(i).id().equals(marker.id())) continue;
            int j = i + direction;
            if (j < 0 || j >= all.size()) return null;
            Marker other = all.get(j);
            return new Edit("chalkline.edit.renumber", List.of(new Change(marker, marker.withNumber(other.number())),
                    new Change(other, other.withNumber(marker.number()))));
        }
        return null;
    }

    public static Edit update(String key, Workspace ws, Collection<Marker> markers, UnaryOperator<Marker> op) {
        List<Change> changes = new ArrayList<>(markers.size());
        for (Marker m : markers) {
            Marker n = op.apply(m);
            if (!n.equals(m) && (!ws.locked(m) || key.equals("chalkline.edit.lock"))) changes.add(new Change(m, n));
        }
        return new Edit(key, changes);
    }

    /** Deletes things together with everything inside them. Locked content is skipped unless its own profile or group goes. */
    public static Edit delete(String key, Workspace ws, Collection<? extends Entity> targets) {
        List<Change> children = new ArrayList<>(), parents = new ArrayList<>();
        java.util.Set<UUID> profiles = new java.util.HashSet<>(), groups = new java.util.HashSet<>(), seen = new java.util.HashSet<>();
        for (Entity e : targets) {
            if (e instanceof Profile p) profiles.add(p.id());
            if (e instanceof Group g) groups.add(g.id());
        }
        for (Entity e : targets) {
            if (ws.locked(e) && !(e instanceof Profile)) continue;
            if (!(e instanceof Profile) && !(e instanceof Group) && seen.add(e.id())) children.add(new Change(e, null));
        }
        if (!profiles.isEmpty() || !groups.isEmpty()) {
            for (Marker m : ws.markers()) if ((profiles.contains(m.profileId()) || groups.contains(m.groupId())) && seen.add(m.id())) children.add(new Change(m, null));
            for (Route r : ws.routes()) if ((profiles.contains(r.profileId()) || groups.contains(r.groupId())) && seen.add(r.id())) children.add(new Change(r, null));
            for (Sequence s : ws.sequences()) if (profiles.contains(s.profileId()) && seen.add(s.id())) children.add(new Change(s, null));
            for (Waypoint w : ws.waypoints()) if (profiles.contains(w.profileId()) && seen.add(w.id())) children.add(new Change(w, null));
            for (Group g : ws.groups()) if (profiles.contains(g.profileId()) || groups.contains(g.id())) parents.add(new Change(g, null));
            for (UUID id : profiles) if (ws.profile(id) != null) parents.add(new Change(ws.profile(id), null));
        }
        children.addAll(parents);
        return new Edit(key, children);
    }

    /** Copies a profile with everything in it. The copy gets fresh ids throughout. */
    public static Edit duplicate(Workspace ws, Profile p, String name, long now) {
        List<Change> changes = new ArrayList<>();
        java.util.Map<UUID, UUID> ids = new java.util.HashMap<>();
        java.util.function.Function<UUID, UUID> fresh = id -> id == null ? null : ids.computeIfAbsent(id, k -> UUID.randomUUID());
        Profile copy = p.withIdentity(fresh.apply(p.id()), name, ws.profiles().size()).withLocked(false).withModified(now);
        changes.add(new Change(null, copy));
        for (Group g : ws.groupsOf(p.id())) changes.add(new Change(null, g.withParent(fresh.apply(g.id()), copy.id())));
        for (Marker m : ws.markers()) if (m.profileId().equals(p.id())) changes.add(new Change(null, m.withParent(fresh.apply(m.id()), copy.id(), fresh.apply(m.groupId()))));
        for (Route r : ws.routes()) if (r.profileId().equals(p.id())) changes.add(new Change(null, r.withParent(fresh.apply(r.id()), copy.id(), fresh.apply(r.groupId()), r.dimension())));
        for (Sequence s : ws.sequences()) {
            if (!s.profileId().equals(p.id())) continue;
            List<Sequence.Step> steps = new ArrayList<>();
            for (Sequence.Step st : s.steps()) steps.add(new Sequence.Step(st.text(), ws.marker(st.markerId()) == null ? null : fresh.apply(st.markerId())));
            changes.add(new Change(null, s.withParent(fresh.apply(s.id()), copy.id()).withSteps(steps)));
        }
        for (Waypoint w : ws.waypoints()) {
            if (p.id().equals(w.profileId())) changes.add(new Change(null, w.copy(fresh.apply(w.id()), w.name(), now).withProfile(copy.id())));
        }
        return new Edit("chalkline.edit.duplicate_profile", changes);
    }
}
