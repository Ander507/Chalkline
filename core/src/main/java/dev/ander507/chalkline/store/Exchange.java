package dev.ander507.chalkline.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonWriter;
import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.edit.WorldIndex;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Preset;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Waypoint;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * The {@code .chalkline} sharing format: plain UTF-8 JSON with {@code "format":"chalkline","version":1}. It holds only
 * what was chosen: no server, user, workspace or time information. In relative files positions are stored minus the
 * export origin, and the origin itself is not written. Imported files are treated as hostile.
 */
public final class Exchange {
    public static final int VERSION = 1;
    public static final long MAX_BYTES = 16 << 20;
    public static final int MAX_MARKERS = 50_000, MAX_ROUTES = 2_000, MAX_GROUPS = 1_000, MAX_PROFILES = 200,
            MAX_SEQUENCES = 1_000, MAX_PRESETS = 500, MAX_PALETTES = 100, MAX_WAYPOINTS = 10_000, MAX_DEPTH = 32;

    public record ExportOptions(boolean relative, int ox, int oy, int oz, boolean notes, boolean descriptions) { }

    public record Content(List<Profile> profiles, List<Group> groups, List<Marker> markers, List<Route> routes,
                          List<Sequence> sequences, List<Preset> presets, List<Palettes.Palette> palettes, List<Waypoint> waypoints) { }

    /** @param min lowest block of all markers, route points and waypoints, zero when there are none */
    public record Preview(Content content, boolean relative, int skipped, int[] min, int[] max, Set<String> dimensions) { }

    public enum Duplicates { SKIP, REPLACE, KEEP_BOTH }

    /**
     * Mirroring is applied first, then rotation (both around block 0,0,0 of the file), then the offset.
     *
     * @param intoProfile null creates the file's profiles
     * @param dimension   null keeps the file's dimensions
     */
    public record ImportOptions(UUID intoProfile, int dx, int dy, int dz, int quarterTurns, boolean mirrorX, boolean mirrorZ,
                                String dimension, Duplicates duplicates) { }

    private Exchange() { }

    // ---- Export ----

    public static void write(OutputStream out, Content c, ExportOptions o) throws IOException {
        int ox = o.relative ? o.ox : 0, oy = o.relative ? o.oy : 0, oz = o.relative ? o.oz : 0;
        List<Profile> profiles = c.profiles.stream().map(p -> new Profile(p.id(), p.name(), o.descriptions ? p.description() : "",
                o.notes ? p.notes() : "", p.icon(), p.color(), 0, 0, p.visible(), p.locked(), p.order())).toList();
        // Expiry and creation time are wall-clock moments, so neither leaves the machine
        List<Marker> markers = c.markers.stream().map(m -> new Marker(m.id(), m.profileId(), m.groupId(), m.type(), m.dimension(),
                m.x() - ox, m.y() - oy, m.z() - oz, m.face(), m.px(), m.py(), m.pz(), m.box(), m.rotation(), m.style(), m.label(),
                o.descriptions ? m.description() : "", m.number(), m.visible(), m.locked(), 0, Expiry.NEVER)).toList();
        List<Route> routes = c.routes.stream().map(r -> new Route(r.id(), r.profileId(), r.groupId(), r.dimension(), r.name(),
                r.points().stream().map(p -> new Route.Point(p.x() - ox, p.y() - oy, p.z() - oz, p.label())).toList(),
                r.color(), r.thickness(), r.style(), r.animated(), r.numbered(), r.closed(), r.visible(), r.locked(), 0)).toList();
        List<Sequence> sequences = c.sequences.stream().map(s -> new Sequence(s.id(), s.profileId(), s.name(),
                o.descriptions ? s.description() : "", s.steps(), 0)).toList();

        // A waypoint whose profile is not in the file travels without one
        Set<UUID> included = new HashSet<>();
        for (Profile p : profiles) included.add(p.id());
        List<Waypoint> waypoints = c.waypoints.stream().map(p -> new Waypoint(p.id(), included.contains(p.profileId()) ? p.profileId() : null,
                p.folder(), p.category(), p.name(), o.descriptions ? p.description() : "", p.dimension(), p.x() - ox, p.y() - oy, p.z() - oz,
                p.color(), p.icon(), p.visible(), p.detail(), p.range(), Expiry.NEVER, 0)).toList();

        Writer text = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        JsonWriter w = new JsonWriter(text);
        w.beginObject();
        w.name("format").value("chalkline");
        w.name("version").value(VERSION);
        w.name("kind").value(kind(c));
        w.name("relative").value(o.relative);
        Map<Style, Integer> styles = Codec.writeStyles(w, markers);
        Codec.array(w, "profiles", profiles, Codec::encode);
        Codec.array(w, "groups", c.groups, Codec::encode);
        Codec.array(w, "markers", markers, m -> Codec.encode(m, styles.get(m.style())));
        Codec.array(w, "routes", routes, Codec::encode);
        Codec.array(w, "sequences", sequences, Codec::encode);
        Codec.array(w, "waypoints", waypoints, Codec::encode);
        Codec.array(w, "presets", c.presets, Codec::encode);
        Codec.array(w, "palettes", c.palettes, Palettes::encode);
        w.endObject();
        w.flush();
    }

    private static String kind(Content c) {
        if (!c.markers.isEmpty() || !c.routes.isEmpty() || !c.sequences.isEmpty()) return c.profiles.size() == 1 ? "profile" : "collection";
        if (!c.waypoints.isEmpty()) return "waypoints";
        return !c.presets.isEmpty() ? "presets" : !c.palettes.isEmpty() ? "palettes" : "collection";
    }

    // ---- Import ----

    public static Preview read(Path file) throws ExchangeException {
        try (InputStream in = Files.newInputStream(file)) {
            return read(in, Files.size(file));
        } catch (IOException e) {
            throw new ExchangeException("unreadable");
        }
    }

    /** @param size the announced length; the stream is cut off at the limit whatever it says */
    public static Preview read(InputStream in, long size) throws ExchangeException {
        if (size > MAX_BYTES) throw new ExchangeException("too_large");
        String json;
        try {
            byte[] bytes = in.readNBytes((int) MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) throw new ExchangeException("too_large");
            json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            throw new ExchangeException("malformed");
        } catch (IOException e) {
            throw new ExchangeException("unreadable");
        }
        checkDepth(json);
        try {
            return decode(JsonParser.parseString(json).getAsJsonObject());
        } catch (RuntimeException | StackOverflowError e) {
            throw new ExchangeException("malformed");
        }
    }

    /** Gson recurses once per level, so nesting is bounded before it sees the text. */
    private static void checkDepth(String json) throws ExchangeException {
        int depth = 0;
        char quote = 0;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (quote != 0) {
                if (c == '\\') i++;
                else if (c == quote) quote = 0;
            } else if (c == '"' || c == '\'') {
                quote = c; // Gson's lenient mode also takes single quotes
            } else if (c == '/' || c == '#') {
                // A comment could hide an unbalanced quote from this scan, and we never write any
                throw new ExchangeException("malformed");
            } else if (c == '{' || c == '[') {
                if (++depth > MAX_DEPTH) throw new ExchangeException("too_deep");
            } else if (c == '}' || c == ']') {
                depth--;
            }
        }
    }

    private static Preview decode(JsonObject o) throws ExchangeException {
        if (!Codec.str(o, "format").equals("chalkline")) throw new ExchangeException("not_chalkline");
        double version = Codec.num(o, "version", 0);
        if (version > VERSION) throw new ExchangeException("version");
        if (version < 1) throw new ExchangeException("malformed");
        Codec.Reading read = new Codec.Reading();
        for (JsonElement e : list(o, "styles", MAX_MARKERS)) read.entry("styles", e, Codec.SCHEMA);
        String[] sections = {"profiles", "groups", "markers", "routes", "sequences", "waypoints"};
        int[] limits = {MAX_PROFILES, MAX_GROUPS, MAX_MARKERS, MAX_ROUTES, MAX_SEQUENCES, MAX_WAYPOINTS};
        for (int i = 0; i < sections.length; i++) {
            for (JsonElement e : list(o, sections[i], limits[i])) {
                if (sections[i].equals("routes") && e.isJsonObject() && e.getAsJsonObject().get("pts") instanceof JsonArray pts
                        && pts.size() > Route.MAX_POINTS) throw new ExchangeException("too_many");
                read.entry(sections[i], e, Codec.SCHEMA);
            }
        }
        List<Preset> presets = new ArrayList<>();
        for (JsonElement e : list(o, "presets", MAX_PRESETS)) {
            try {
                presets.add(Codec.preset(e.getAsJsonObject()));
            } catch (RuntimeException bad) {
                read.skipped++;
            }
        }
        List<Palettes.Palette> palettes = new ArrayList<>();
        for (JsonElement e : list(o, "palettes", MAX_PALETTES)) {
            try {
                palettes.add(Palettes.decode(e.getAsJsonObject()));
            } catch (RuntimeException bad) {
                read.skipped++;
            }
        }
        Workspace.Snapshot s = read.link();
        Content content = new Content(s.profiles(), s.groups(), s.markers(), s.routes(), s.sequences(), presets, palettes, s.waypoints());

        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        Set<String> dimensions = new TreeSet<>();
        for (Marker m : content.markers) {
            dimensions.add(m.dimension());
            bounds(min, max, m.x(), m.y(), m.z());
        }
        for (Route r : content.routes) {
            dimensions.add(r.dimension());
            for (Route.Point p : r.points()) bounds(min, max, (int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()));
        }
        for (Waypoint w : content.waypoints) {
            dimensions.add(w.dimension());
            bounds(min, max, w.x(), w.y(), w.z());
        }
        if (min[0] > max[0]) {
            min = new int[3];
            max = new int[3];
        }
        return new Preview(content, Codec.bool(o, "relative", false), read.skipped, min, max, dimensions);
    }

    private static JsonArray list(JsonObject o, String key, int limit) throws ExchangeException {
        if (!o.has(key)) return new JsonArray();
        JsonArray a = o.getAsJsonArray(key);
        if (a.size() > limit) throw new ExchangeException("too_many");
        return a;
    }

    private static void bounds(int[] min, int[] max, int x, int y, int z) {
        int[] p = {x, y, z};
        for (int i = 0; i < 3; i++) {
            min[i] = Math.min(min[i], p[i]);
            max[i] = Math.max(max[i], p[i]);
        }
    }

    // ---- Placing an import ----

    /** One undoable edit. All ids are new; anything that would land outside the world is left out. */
    public static Edit plan(Preview preview, Workspace target, ImportOptions o) {
        Content c = preview.content;
        List<Change> changes = new ArrayList<>();
        Map<UUID, UUID> profiles = new HashMap<>(), groups = new HashMap<>(), markers = new HashMap<>();

        if (o.intoProfile != null) {
            if (target.profile(o.intoProfile) == null) throw new IllegalArgumentException("no such profile");
            for (Profile p : c.profiles) profiles.put(p.id(), o.intoProfile);
        } else {
            int order = target.profiles().size();
            long now = System.currentTimeMillis();
            for (Profile p : c.profiles) {
                Profile copy = new Profile(UUID.randomUUID(), p.name(), p.description(), p.notes(), p.icon(), p.color(), now, now,
                        p.visible(), p.locked(), order++);
                profiles.put(p.id(), copy.id());
                changes.add(new Change(null, copy));
            }
        }
        for (Group g : c.groups) {
            Group copy = g.withParent(UUID.randomUUID(), profiles.get(g.profileId()));
            groups.put(g.id(), copy.id());
            changes.add(new Change(null, copy));
        }

        Set<UUID> replaced = new HashSet<>();
        for (Marker m : c.markers) {
            Marker placed = place(m, o, profiles.get(m.profileId()), groups.get(m.groupId()));
            if (placed == null) continue;
            if (o.intoProfile != null && o.duplicates != Duplicates.KEEP_BOTH) {
                Marker twin = twin(target, placed);
                if (twin != null) {
                    if (o.duplicates == Duplicates.SKIP || target.locked(twin)) {
                        markers.put(m.id(), twin.id());
                        continue;
                    }
                    if (replaced.add(twin.id())) changes.add(new Change(twin, null));
                }
            }
            markers.put(m.id(), placed.id());
            changes.add(new Change(null, placed));
        }
        for (Route r : c.routes) {
            Route placed = place(r, o, profiles.get(r.profileId()), groups.get(r.groupId()));
            if (placed != null) changes.add(new Change(null, placed));
        }
        for (Sequence s : c.sequences) {
            Sequence copy = s.withParent(UUID.randomUUID(), profiles.get(s.profileId()));
            changes.add(new Change(null, copy.withSteps(s.steps().stream()
                    .map(step -> new Sequence.Step(step.text(), markers.get(step.markerId()))).toList())));
        }
        waypoints(c, target, o, profiles, changes);
        return new Edit("chalkline.edit.import", changes);
    }

    /** Waypoints without a profile are compared with those already here, so importing a file twice adds them once. */
    private static void waypoints(Content c, Workspace target, ImportOptions o, Map<UUID, UUID> profiles, List<Change> changes) {
        if (c.waypoints.isEmpty()) return;
        record Place(UUID profile, String dimension, int x, int y, int z, String name) {
            static Place of(Waypoint w) {
                return new Place(w.profileId(), w.dimension(), w.x(), w.y(), w.z(), w.name());
            }
        }
        Map<Place, Waypoint> here = new HashMap<>();
        if (o.duplicates != Duplicates.KEEP_BOTH) for (Waypoint w : target.waypoints()) here.put(Place.of(w), w);
        long now = System.currentTimeMillis();
        for (Waypoint w : c.waypoints) {
            long x = o.mirrorX ? -(long) w.x() : w.x(), z = o.mirrorZ ? -(long) w.z() : w.z();
            for (int i = 0; i < Math.floorMod(o.quarterTurns, 4); i++) {
                long t = x;
                x = -z;
                z = t;
            }
            x += o.dx;
            z += o.dz;
            long y = (long) w.y() + o.dy;
            if (!Marker.validPosition(x, y, z)) continue;
            Waypoint placed = w.copy(UUID.randomUUID(), w.name(), now).withProfile(profiles.get(w.profileId()))
                    .withPosition(dimension(o, w.dimension()), (int) x, (int) y, (int) z);
            Waypoint twin = here.get(Place.of(placed));
            if (twin != null) {
                if (o.duplicates == Duplicates.SKIP || target.locked(twin)) continue;
                here.remove(Place.of(placed));
                changes.add(new Change(twin, null));
            }
            changes.add(new Change(null, placed));
        }
    }

    private static Marker twin(Workspace target, Marker m) {
        WorldIndex index = target.index(m.dimension());
        if (index == null) return null;
        for (Marker other : index.at(m.x(), m.y(), m.z())) {
            if (other.profileId().equals(m.profileId()) && other.type() == m.type()
                    && (m.type() == MarkerType.BLOCK || other.face() == m.face())) return other;
        }
        return null;
    }

    private static Marker place(Marker m, ImportOptions o, UUID profile, UUID group) {
        long x = o.mirrorX ? -(long) m.x() : m.x(), z = o.mirrorZ ? -(long) m.z() : m.z();
        float px = o.mirrorX ? 1 - m.px() : m.px(), pz = o.mirrorZ ? 1 - m.pz() : m.pz();
        int q = Math.floorMod(o.quarterTurns, 4);
        for (int i = 0; i < q; i++) {
            long t = x;
            x = -z;
            z = t;
            float h = px;
            px = 1 - pz;
            pz = h;
        }
        x += o.dx;
        z += o.dz;
        long y = (long) m.y() + o.dy;
        if (!Marker.validPosition(x, y, z)) return null;
        // Symbol rotation is as seen looking at the face, so it runs the other way on an underside
        int turn = m.rotation();
        if (o.mirrorX) turn = -turn;
        if (o.mirrorZ) turn = 2 - turn;
        turn += m.face() == Face.DOWN ? -q : q;
        return new Marker(UUID.randomUUID(), profile, group, m.type(), dimension(o, m.dimension()), (int) x, (int) y, (int) z,
                m.face().mirrored(o.mirrorX, o.mirrorZ).rotated(q), px, m.py(), pz, m.box().mirrored(o.mirrorX, o.mirrorZ).rotated(q),
                turn, m.style(), m.label(), m.description(), m.number(), m.visible(), m.locked(), System.currentTimeMillis(), m.expiry());
    }

    private static Route place(Route r, ImportOptions o, UUID profile, UUID group) {
        List<Route.Point> points = new ArrayList<>(r.points().size());
        for (Route.Point p : r.points()) {
            // Continuous positions turn around the middle of block 0,0 so that each stays inside its turned block
            double x = o.mirrorX ? 1 - p.x() : p.x(), z = o.mirrorZ ? 1 - p.z() : p.z();
            for (int i = 0; i < Math.floorMod(o.quarterTurns, 4); i++) {
                double t = x;
                x = 1 - z;
                z = t;
            }
            x += o.dx;
            z += o.dz;
            double y = p.y() + o.dy;
            if (!Marker.validPosition((long) Math.floor(x), (long) Math.floor(y), (long) Math.floor(z))) return null;
            points.add(new Route.Point(x, y, z, p.label()));
        }
        return r.withParent(UUID.randomUUID(), profile, group, dimension(o, r.dimension())).withPoints(points);
    }

    private static String dimension(ImportOptions o, String own) {
        return o.dimension != null ? o.dimension : own;
    }

    // ---- File names ----

    /** A name without path parts that every operating system accepts, without extension. */
    public static String safeFileName(String name) {
        String s = name == null ? "" : name.replaceAll("[^\\p{L}\\p{N} ._-]", "_");
        if (s.length() > 64) s = s.substring(0, 64);
        s = s.replaceAll("^[. ]+|[. ]+$", "");
        if (s.isEmpty()) return "chalkline";
        String stem = s.split("\\.", 2)[0].strip().toUpperCase(Locale.ROOT);
        return stem.matches("CON|PRN|AUX|NUL|(COM|LPT)[0-9]") ? "_" + s : s;
    }
}
