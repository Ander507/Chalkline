package dev.ander507.chalkline.store;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Entity;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Note;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.PointShape;
import dev.ander507.chalkline.model.PracticeSession;
import dev.ander507.chalkline.model.Preset;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.RouteStyle;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.Waypoint;
import dev.ander507.chalkline.model.SymbolLook;
import dev.ander507.chalkline.model.Text;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * JSON form of everything Chalkline stores. Keys are short and default values are left out. Decoding a single entry
 * throws on anything unusable; callers skip that entry and count it.
 */
public final class Codec {
    public static final int SCHEMA = 1;
    private static final int MAX_DIMENSION = 128;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    /** Step i upgrades schema i to i + 1. It sees every entry with the name of the array holding it. */
    private static final List<BiConsumer<String, JsonObject>> MIGRATIONS = List.of(
            // v0 called the outline colour of a style "color"
            (section, o) -> {
                if (section.equals("styles") && o.has("color")) o.add("l", o.remove("color"));
            });

    /** A workspace file read from disk. */
    public record Decoded(Workspace.Snapshot snapshot, int skipped) { }

    /** The file was written by a newer Chalkline. */
    public static final class TooNewException extends IOException {
        TooNewException(int schema) {
            super("schema " + schema);
        }
    }

    private Codec() { }

    static void migrate(String section, JsonObject o, int from) {
        for (int i = from; i < SCHEMA; i++) MIGRATIONS.get(i).accept(section, o);
    }

    // ---- Workspace files ----

    public static void writeWorkspace(OutputStream out, Workspace.Snapshot s) throws IOException {
        Writer text = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        JsonWriter w = new JsonWriter(text);
        w.beginObject();
        w.name("schema").value(SCHEMA);
        if (s.activeProfile() != null) w.name("activeProfile").value(s.activeProfile().toString());
        if (s.activeGroup() != null) w.name("activeGroup").value(s.activeGroup().toString());
        Map<Style, Integer> styles = writeStyles(w, s.markers()); // Must precede the markers for streaming reads
        array(w, "profiles", s.profiles(), Codec::encode);
        array(w, "groups", s.groups(), Codec::encode);
        array(w, "markers", s.markers(), m -> encode(m, styles.get(m.style())));
        array(w, "routes", s.routes(), Codec::encode);
        array(w, "sequences", s.sequences(), Codec::encode);
        array(w, "notes", s.notes(), Codec::encode);
        array(w, "sessions", s.sessions(), Codec::encode);
        array(w, "waypoints", s.waypoints(), Codec::encode);
        w.endObject();
        w.flush();
    }

    static Map<Style, Integer> writeStyles(JsonWriter w, List<Marker> markers) throws IOException {
        Map<Style, Integer> styles = new LinkedHashMap<>();
        for (Marker m : markers) styles.putIfAbsent(m.style(), styles.size());
        array(w, "styles", new ArrayList<>(styles.keySet()), Codec::encode);
        return styles;
    }

    static <T> void array(JsonWriter w, String name, List<T> list, Function<T, JsonObject> encoder) throws IOException {
        w.name(name).beginArray();
        for (T t : list) GSON.toJson(encoder.apply(t), w);
        w.endArray();
    }

    /** Reads element by element. Anything that breaks the JSON itself throws; a bad entry is only counted. */
    public static Decoded readWorkspace(InputStream in) throws IOException {
        JsonReader r = new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        Reading read = new Reading();
        int schema = -1;
        UUID activeProfile = null, activeGroup = null;
        r.beginObject();
        while (r.hasNext()) {
            String name = r.nextName();
            if (name.equals("schema")) {
                schema = r.nextInt();
                if (schema > SCHEMA) throw new TooNewException(schema);
                if (schema < 0) throw new IOException("bad schema");
            } else if (name.equals("activeProfile")) {
                activeProfile = idOrNull(r.nextString());
            } else if (name.equals("activeGroup")) {
                activeGroup = idOrNull(r.nextString());
            } else if (r.peek() == JsonToken.BEGIN_ARRAY) {
                if (schema < 0) throw new IOException("no schema");
                r.beginArray();
                while (r.hasNext()) read.entry(name, JsonParser.parseReader(r), schema);
                r.endArray();
            } else {
                r.skipValue();
            }
        }
        r.endObject();
        if (schema < 0 || r.peek() != JsonToken.END_DOCUMENT) throw new IOException("not a workspace file");
        Workspace.Snapshot s = read.link();
        return new Decoded(new Workspace.Snapshot(activeProfile, activeGroup, s.profiles(), s.groups(), s.markers(), s.routes(),
                s.sequences(), s.notes(), s.sessions(), s.waypoints()), read.skipped);
    }

    /** Collects entries and then drops those without a parent or with a repeated id, so nothing vanishes unnoticed. */
    static final class Reading {
        private final List<Style> styles = new ArrayList<>();
        private final List<Profile> profiles = new ArrayList<>();
        private final List<Group> groups = new ArrayList<>();
        private final List<Marker> markers = new ArrayList<>();
        private final List<Route> routes = new ArrayList<>();
        private final List<Sequence> sequences = new ArrayList<>();
        private final List<Note> notes = new ArrayList<>();
        private final List<PracticeSession> sessions = new ArrayList<>();
        private final List<Waypoint> waypoints = new ArrayList<>();
        int skipped;

        void entry(String section, JsonElement e, int schema) {
            try {
                JsonObject o = e.getAsJsonObject();
                migrate(section, o, schema);
                switch (section) {
                    case "styles" -> styles.add(style(o));
                    case "profiles" -> profiles.add(profile(o));
                    case "groups" -> groups.add(group(o));
                    case "markers" -> markers.add(marker(o, styles));
                    case "routes" -> routes.add(route(o));
                    case "sequences" -> sequences.add(sequence(o));
                    case "notes" -> notes.add(note(o));
                    case "sessions" -> sessions.add(session(o));
                    case "waypoints" -> waypoints.add(waypoint(o));
                    default -> { }
                }
            } catch (RuntimeException bad) {
                if (section.equals("styles")) styles.add(fallbackStyle()); // Keeps later indexes right
                skipped++;
            }
        }

        Workspace.Snapshot link() {
            Set<UUID> ids = new HashSet<>();
            List<Profile> ps = unique(profiles, ids);
            Set<UUID> profileIds = new HashSet<>();
            for (Profile p : ps) profileIds.add(p.id());
            List<Group> gs = new ArrayList<>();
            Map<UUID, UUID> groupProfile = new HashMap<>();
            for (Group g : groups) {
                if (profileIds.contains(g.profileId()) && ids.add(g.id())) {
                    gs.add(g);
                    groupProfile.put(g.id(), g.profileId());
                } else {
                    skipped++;
                }
            }
            List<Marker> ms = new ArrayList<>(markers.size());
            for (Marker m : markers) {
                if (!profileIds.contains(m.profileId()) || !ids.add(m.id())) {
                    skipped++;
                } else if (m.groupId() != null && !m.profileId().equals(groupProfile.get(m.groupId()))) {
                    ms.add(m.withGroup(null)); // Losing the group is better than losing the marker
                    skipped++;
                } else {
                    ms.add(m);
                }
            }
            List<Route> rs = new ArrayList<>();
            for (Route route : routes) {
                if (!profileIds.contains(route.profileId()) || !ids.add(route.id())) {
                    skipped++;
                } else if (route.groupId() != null && !route.profileId().equals(groupProfile.get(route.groupId()))) {
                    rs.add(route.withGroup(null));
                    skipped++;
                } else {
                    rs.add(route);
                }
            }
            List<Sequence> ss = new ArrayList<>();
            for (Sequence s : sequences) {
                if (profileIds.contains(s.profileId()) && ids.add(s.id())) ss.add(s);
                else skipped++;
            }
            List<Waypoint> ws = new ArrayList<>(waypoints.size());
            for (Waypoint w : unique(waypoints, ids)) {
                boolean known = w.profileId() == null || profileIds.contains(w.profileId());
                ws.add(known ? w : w.withProfile(null)); // The place matters more than the profile it was filed under
                if (!known) skipped++;
            }
            return new Workspace.Snapshot(null, null, ps, gs, ms, rs, ss, unique(notes, ids), unique(sessions, ids), ws);
        }

        private <T extends Entity> List<T> unique(List<T> list, Set<UUID> ids) {
            List<T> out = new ArrayList<>(list.size());
            for (T t : list) {
                if (ids.add(t.id())) out.add(t);
                else skipped++;
            }
            return out;
        }
    }

    private static Style fallbackStyle() {
        return Style.of(Outline.HYBRID, Symbol.NONE, 0xFFFFFF);
    }

    // ---- Encoding ----

    static JsonObject encode(Style s) {
        JsonObject o = new JsonObject();
        o.addProperty("o", s.outline().name());
        SymbolLook look = s.look();
        if (!look.equals(SymbolLook.DEFAULT)) {
            JsonObject at = new JsonObject();
            at.addProperty("p", look.place().name());
            if (look.faces() != 0) at.addProperty("f", look.faces());
            if (look.corner()) at.addProperty("c", true);
            if (look.badge() != SymbolLook.Badge.PLAIN) at.addProperty("b", look.badge().name());
            o.add("at", at);
        }
        o.addProperty("l", s.lineColor());
        o.addProperty("f", s.fillColor());
        o.addProperty("t", s.textColor());
        o.addProperty("sc", s.symbolColor());
        if (s.symbol() != Symbol.NONE) o.addProperty("sy", s.symbol().name());
        if (s.point() != PointShape.DOT) o.addProperty("p", s.point().name());
        if (s.pointSize() != 0.2f) o.addProperty("ps", s.pointSize());
        if (s.labelScale() != 1f) o.addProperty("ls", s.labelScale());
        if (!s.labelBackground()) o.addProperty("lb", false);
        if (s.labelShadow()) o.addProperty("sh", true);
        return o;
    }

    static JsonObject encode(Profile p) {
        JsonObject o = head(p.id());
        text(o, "n", p.name());
        text(o, "de", p.description());
        text(o, "no", p.notes());
        if (p.icon() != Symbol.NONE) o.addProperty("i", p.icon().name());
        o.addProperty("col", p.color());
        number(o, "c", p.created());
        number(o, "m", p.modified());
        number(o, "o", p.order());
        flags(o, p.visible(), p.locked());
        return o;
    }

    static JsonObject encode(Group g) {
        JsonObject o = head(g.id());
        o.addProperty("pr", g.profileId().toString());
        text(o, "n", g.name());
        o.addProperty("col", g.color());
        number(o, "o", g.order());
        flags(o, g.visible(), g.locked());
        return o;
    }

    static JsonObject encode(Marker m, int style) {
        JsonObject o = head(m.id());
        o.addProperty("pr", m.profileId().toString());
        if (m.groupId() != null) o.addProperty("gr", m.groupId().toString());
        o.addProperty("ty", m.type().name());
        o.addProperty("d", m.dimension());
        o.add("at", numbers(m.x(), m.y(), m.z()));
        if (m.face() != Face.UP) o.addProperty("f", m.face().name());
        if (m.px() != 0.5f || m.py() != 0.5f || m.pz() != 0.5f) o.add("h", numbers(m.px(), m.py(), m.pz()));
        Box b = m.box();
        if (!b.equals(Box.FULL)) o.add("b", numbers(b.x0(), b.y0(), b.z0(), b.x1(), b.y1(), b.z1()));
        number(o, "r", m.rotation());
        number(o, "s", style);
        text(o, "l", m.label());
        text(o, "de", m.description());
        number(o, "n", m.number());
        flags(o, m.visible(), m.locked());
        number(o, "c", m.created());
        expiry(o, m.expiry());
        return o;
    }

    static JsonObject encode(Route r) {
        JsonObject o = head(r.id());
        o.addProperty("pr", r.profileId().toString());
        if (r.groupId() != null) o.addProperty("gr", r.groupId().toString());
        o.addProperty("d", r.dimension());
        text(o, "n", r.name());
        JsonArray points = new JsonArray();
        for (Route.Point p : r.points()) {
            JsonArray a = numbers(p.x(), p.y(), p.z());
            if (!p.label().isEmpty()) a.add(p.label());
            points.add(a);
        }
        o.add("pts", points);
        o.addProperty("col", r.color());
        if (r.thickness() != 1) o.addProperty("th", r.thickness());
        o.addProperty("st", r.style().name());
        flag(o, "an", r.animated());
        flag(o, "nu", r.numbered());
        flag(o, "cl", r.closed());
        flags(o, r.visible(), r.locked());
        number(o, "c", r.created());
        return o;
    }

    static JsonObject encode(Sequence s) {
        JsonObject o = head(s.id());
        o.addProperty("pr", s.profileId().toString());
        text(o, "n", s.name());
        text(o, "de", s.description());
        JsonArray steps = new JsonArray();
        for (Sequence.Step step : s.steps()) {
            JsonObject so = new JsonObject();
            text(so, "t", step.text());
            if (step.markerId() != null) so.addProperty("m", step.markerId().toString());
            steps.add(so);
        }
        o.add("steps", steps);
        number(o, "c", s.created());
        return o;
    }

    static JsonObject encode(Note n) {
        JsonObject o = head(n.id());
        text(o, "n", n.title());
        text(o, "b", n.body());
        if (n.dimension() != null) {
            o.addProperty("d", n.dimension());
            o.add("at", numbers(n.x(), n.y(), n.z()));
        }
        number(o, "c", n.created());
        number(o, "m", n.modified());
        return o;
    }

    static JsonObject encode(Waypoint w) {
        JsonObject o = head(w.id());
        if (w.profileId() != null) o.addProperty("pr", w.profileId().toString());
        text(o, "fo", w.folder());
        if (w.category() != Waypoint.Category.PLACE) o.addProperty("ca", w.category().name());
        text(o, "n", w.name());
        text(o, "de", w.description());
        o.addProperty("d", w.dimension());
        o.add("at", numbers(w.x(), w.y(), w.z()));
        o.addProperty("col", w.color());
        if (w.icon() != Symbol.PIN) o.addProperty("i", w.icon().name());
        if (!w.visible()) o.addProperty("v", false);
        if (w.detail() != Waypoint.Detail.DEFAULT) o.addProperty("dl", w.detail().name());
        number(o, "rg", w.range());
        expiry(o, w.expiry());
        number(o, "c", w.created());
        return o;
    }

    static Waypoint waypoint(JsonObject o) {
        JsonArray at = o.getAsJsonArray("at");
        int[] pos = position(finite(at.get(0)), finite(at.get(1)), finite(at.get(2)));
        return new Waypoint(id(o, "id"), optionalId(o, "pr"), str(o, "fo"), constant(o, "ca", Waypoint.Category.PLACE), str(o, "n"), str(o, "de"),
                dimension(o), pos[0], pos[1], pos[2], color(o, "col", 0xFF35D5E8), constant(o, "i", Symbol.PIN), bool(o, "v", true),
                constant(o, "dl", Waypoint.Detail.DEFAULT), (int) Math.max(0, Math.min(Waypoint.MAX_RANGE, num(o, "rg", 0))), expiry(o),
                (long) num(o, "c", 0));
    }

    static JsonObject encode(PracticeSession s) {
        JsonObject o = head(s.id());
        text(o, "n", s.name());
        text(o, "no", s.notes());
        JsonArray attempts = new JsonArray();
        for (PracticeSession.Attempt a : s.attempts()) attempts.add(numbers(a.success() ? 1 : 0, a.millis(), a.at()));
        o.add("a", attempts);
        number(o, "c", s.created());
        return o;
    }

    static JsonObject encode(Preset p) {
        JsonObject o = head(p.id());
        text(o, "n", p.name());
        o.addProperty("ty", p.type().name());
        o.add("s", encode(p.style()));
        text(o, "l", p.label());
        number(o, "e", p.expirySeconds());
        return o;
    }

    // ---- Decoding ----

    /** Older files stored two switches instead of a style. */
    private static RouteStyle routeStyle(JsonObject o) {
        boolean dots = bool(o, "dot", false), arrows = bool(o, "ar", false);
        return constant(o, "st", arrows ? RouteStyle.ARROWS : dots ? RouteStyle.DASHED : RouteStyle.LINE);
    }

    static Style style(JsonObject o) {
        int line = color(o, "l", 0xFFFFFFFF);
        // Files from before the styles were redrawn left the outline out when it was THICK
        Outline outline = Outline.parse(str(o, "o"));
        if (outline == null) outline = Outline.CONTOUR;
        SymbolLook look = SymbolLook.DEFAULT;
        if (o.get("at") instanceof JsonObject at) {
            look = new SymbolLook(constant(at, "p", SymbolLook.Place.CLICKED), (int) num(at, "f", 0), bool(at, "c", false), constant(at, "b", SymbolLook.Badge.PLAIN));
        }
        return new Style(outline, line, color(o, "f", 0x40FFFFFF), color(o, "t", 0xFFF8FAFC),
                color(o, "sc", line), constant(o, "sy", Symbol.NONE), constant(o, "p", PointShape.DOT),
                (float) num(o, "ps", 0.2), (float) num(o, "ls", 1), bool(o, "lb", true), bool(o, "sh", false), look);
    }

    static Profile profile(JsonObject o) {
        return new Profile(id(o, "id"), str(o, "n"), str(o, "de"), str(o, "no"), constant(o, "i", Symbol.NONE),
                color(o, "col", -1), (long) num(o, "c", 0), (long) num(o, "m", 0), bool(o, "v", true), bool(o, "lk", false), integer(o, "o"));
    }

    static Group group(JsonObject o) {
        return new Group(id(o, "id"), id(o, "pr"), str(o, "n"), color(o, "col", -1), bool(o, "v", true), bool(o, "lk", false), integer(o, "o"));
    }

    static Marker marker(JsonObject o, List<Style> styles) {
        int s = integer(o, "s");
        Style style = s >= 0 && s < styles.size() ? styles.get(s) : fallbackStyle();
        JsonArray at = o.getAsJsonArray("at");
        int[] pos = position(finite(at.get(0)), finite(at.get(1)), finite(at.get(2)));
        float px = 0.5f, py = 0.5f, pz = 0.5f;
        if (o.has("h")) {
            JsonArray h = o.getAsJsonArray("h");
            px = (float) finite(h.get(0));
            py = (float) finite(h.get(1));
            pz = (float) finite(h.get(2));
        }
        Box box = Box.FULL;
        if (o.has("b")) {
            JsonArray b = o.getAsJsonArray("b");
            box = Box.of(finite(b.get(0)), finite(b.get(1)), finite(b.get(2)), finite(b.get(3)), finite(b.get(4)), finite(b.get(5)));
        }
        Expiry expiry = expiry(o);
        MarkerType type = MarkerType.valueOf(o.get("ty").getAsString()); // An unknown type cannot be guessed
        return new Marker(id(o, "id"), id(o, "pr"), optionalId(o, "gr"), type, dimension(o), pos[0], pos[1], pos[2],
                constant(o, "f", Face.UP), px, py, pz, box, integer(o, "r"), style, str(o, "l"), str(o, "de"), integer(o, "n"),
                bool(o, "v", true), bool(o, "lk", false), (long) num(o, "c", 0), expiry);
    }

    static Route route(JsonObject o) {
        List<Route.Point> points = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("pts")) {
            if (points.size() == Route.MAX_POINTS) break;
            JsonArray a = e.getAsJsonArray();
            double x = finite(a.get(0)), y = finite(a.get(1)), z = finite(a.get(2));
            position(Math.floor(x), Math.floor(y), Math.floor(z));
            points.add(new Route.Point(x, y, z, a.size() > 3 ? a.get(3).getAsString() : ""));
        }
        return new Route(id(o, "id"), id(o, "pr"), optionalId(o, "gr"), dimension(o), str(o, "n"), points, color(o, "col", -1),
                integer(o, "th"), routeStyle(o), bool(o, "an", false), bool(o, "nu", false), bool(o, "cl", false),
                bool(o, "v", true), bool(o, "lk", false), (long) num(o, "c", 0));
    }

    static Sequence sequence(JsonObject o) {
        List<Sequence.Step> steps = new ArrayList<>();
        if (o.has("steps")) {
            for (JsonElement e : o.getAsJsonArray("steps")) {
                if (steps.size() == Sequence.MAX_STEPS) break;
                JsonObject s = e.getAsJsonObject();
                steps.add(new Sequence.Step(str(s, "t"), optionalId(s, "m")));
            }
        }
        return new Sequence(id(o, "id"), id(o, "pr"), str(o, "n"), str(o, "de"), steps, (long) num(o, "c", 0));
    }

    static Note note(JsonObject o) {
        String dim = null;
        int[] pos = new int[3];
        if (o.has("d")) {
            dim = dimension(o);
            JsonArray at = o.getAsJsonArray("at");
            pos = position(finite(at.get(0)), finite(at.get(1)), finite(at.get(2)));
        }
        return new Note(id(o, "id"), str(o, "n"), str(o, "b"), dim, pos[0], pos[1], pos[2], (long) num(o, "c", 0), (long) num(o, "m", 0));
    }

    static PracticeSession session(JsonObject o) {
        List<PracticeSession.Attempt> attempts = new ArrayList<>();
        if (o.has("a")) {
            for (JsonElement e : o.getAsJsonArray("a")) {
                if (attempts.size() == PracticeSession.MAX_ATTEMPTS) break;
                JsonArray a = e.getAsJsonArray();
                attempts.add(new PracticeSession.Attempt(finite(a.get(0)) != 0, (long) finite(a.get(1)), (long) finite(a.get(2))));
            }
        }
        return new PracticeSession(id(o, "id"), str(o, "n"), str(o, "no"), attempts, (long) num(o, "c", 0));
    }

    static Preset preset(JsonObject o) {
        return new Preset(id(o, "id"), str(o, "n"), constant(o, "ty", MarkerType.BLOCK),
                style(o.has("s") ? o.getAsJsonObject("s") : new JsonObject()), str(o, "l"), integer(o, "e"));
    }

    // ---- Small helpers ----

    private static JsonObject head(UUID id) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id.toString());
        return o;
    }

    private static void text(JsonObject o, String key, String value) {
        if (!value.isEmpty()) o.addProperty(key, value);
    }

    private static void expiry(JsonObject o, Expiry e) {
        if (e.temporary()) {
            JsonArray ex = new JsonArray();
            ex.add(e.kind().name());
            ex.add(e.at());
            o.add("ex", ex);
        }
    }

    private static Expiry expiry(JsonObject o) {
        Expiry expiry = Expiry.NEVER;
        if (o.has("ex")) {
            JsonArray ex = o.getAsJsonArray("ex");
            Expiry.Kind kind = Expiry.Kind.valueOf(ex.get(0).getAsString());
            if (kind == Expiry.Kind.DISCONNECT) expiry = Expiry.DISCONNECT;
            else if (kind == Expiry.Kind.TIME) expiry = new Expiry(kind, (long) finite(ex.get(1)));
        }
        return expiry;
    }

    private static void number(JsonObject o, String key, long value) {
        if (value != 0) o.addProperty(key, value);
    }

    private static void flag(JsonObject o, String key, boolean value) {
        if (value) o.addProperty(key, true);
    }

    private static void flags(JsonObject o, boolean visible, boolean locked) {
        if (!visible) o.addProperty("v", false);
        flag(o, "lk", locked);
    }

    private static JsonArray numbers(Number... values) {
        JsonArray a = new JsonArray(values.length);
        for (Number n : values) a.add(n);
        return a;
    }

    static double finite(JsonElement e) {
        if (!e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException("not a number");
        double v = e.getAsDouble();
        if (!Double.isFinite(v)) throw new IllegalArgumentException("not finite");
        return v;
    }

    static double num(JsonObject o, String key, double fallback) {
        return o.has(key) ? finite(o.get(key)) : fallback;
    }

    private static int integer(JsonObject o, String key) {
        double v = num(o, key, 0);
        if (v < Integer.MIN_VALUE || v > Integer.MAX_VALUE) throw new IllegalArgumentException("out of range");
        return (int) v;
    }

    /** ARGB, accepted both signed and unsigned. */
    static int color(JsonObject o, String key, int fallback) {
        double v = num(o, key, fallback);
        if (v < Integer.MIN_VALUE || v > 0xFFFFFFFFL) throw new IllegalArgumentException("not a colour");
        return (int) (long) v;
    }

    private static int[] position(double x, double y, double z) {
        // Compared as doubles first: a huge value would saturate or wrap when cast
        if (Math.abs(x) > Marker.MAX_XZ || Math.abs(y) > Marker.MAX_Y || Math.abs(z) > Marker.MAX_XZ) {
            throw new IllegalArgumentException("position out of range");
        }
        return new int[]{(int) x, (int) y, (int) z};
    }

    static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : "";
    }

    static boolean bool(JsonObject o, String key, boolean fallback) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : fallback;
    }

    static <E extends Enum<E>> E constant(JsonObject o, String key, E fallback) {
        String name = str(o, key).toUpperCase(Locale.ROOT);
        for (E e : fallback.getDeclaringClass().getEnumConstants()) if (e.name().equals(name)) return e;
        return fallback;
    }

    private static String dimension(JsonObject o) {
        String d = Text.line(str(o, "d"), MAX_DIMENSION);
        if (d.isEmpty()) throw new IllegalArgumentException("no dimension");
        return d;
    }

    static UUID id(JsonObject o, String key) {
        return UUID.fromString(o.get(key).getAsString());
    }

    private static UUID optionalId(JsonObject o, String key) {
        return o.has(key) ? id(o, key) : null;
    }

    static UUID idOrNull(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
