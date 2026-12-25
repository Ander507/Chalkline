package dev.ander507.chalkline.geom;

import dev.ander507.chalkline.edit.WaypointIndex;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Waypoint;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * Lays out waypoint labels. They stand at their real place in the world, so the adapter can draw them with the ordinary
 * depth test, but keep one size on screen and sit on whole screen pixels, so their pixel text stays sharp.
 *
 * <p>Labels never cover each other: the selected and then the nearest one is placed first, the ones it would cover shrink
 * to their icon, and those without room even for that are left out until the view changes.
 */
public final class WaypointLayer {
    /** Blocks the camera moves before the nearby waypoints are collected again. */
    private static final double SLACK = 16;
    private static final int PAD = 3, ICON = 12, LINE = 10, CARET = 3;
    /** Labels right in front of the face are only in the way. */
    private static final double NEAR = 1.5, NEAR_FULL = 4;

    /** Which parts of a label are shown. */
    public record Parts(boolean icon, boolean name, boolean distance, boolean coordinates) {
        public static final Parts COMPACT = new Parts(true, false, true, false), STANDARD = new Parts(true, true, true, false),
                DETAILED = new Parts(true, true, true, true);
    }

    public record Options(boolean on, Parts parts, int range, double fadeStart, int limit, double scale, double background,
                          boolean shadow, boolean coordinatesAllowed) { }

    /**
     * @param rx     right, up and forward axes of the camera
     * @param tanX   tangent of half the horizontal field of view
     * @param width  of the viewport in screen pixels
     * @param far    blocks beyond which no terrain is loaded; labels farther away are drawn there, behind all terrain
     */
    public record Camera(double x, double y, double z, double rx, double ry, double rz, double ux, double uy, double uz,
                         double fx, double fy, double fz, double tanX, double tanY, int width, int height, double far) { }

    /** Sizes are in font pixels; the label's anchor, the tip of its caret, is at 0, 0 and y runs down. */
    public static final class Label {
        public Waypoint waypoint;
        /** Position relative to the camera. */
        public double x, y, z;
        /** Blocks per font pixel. */
        public double unit;
        public float alpha;
        public int left, top, right, bottom;
        public boolean icon, selected;
        public String name = "", detail = "", coordinates = "";
        public int nameWidth;

        public int textX() {
            return left + PAD + (icon ? ICON + (name.isEmpty() && detail.isEmpty() && coordinates.isEmpty() ? 0 : 3) : 0);
        }

        public boolean twoLines() {
            return !coordinates.isEmpty() && !(name.isEmpty() && detail.isEmpty());
        }

        public int textY() {
            return twoLines() ? top + PAD : top + (bottom - top - 7) / 2;
        }

        public int iconY() {
            return top + (bottom - top - ICON) / 2;
        }

        public int iconX() {
            return left + PAD;
        }
    }

    /** Text of one waypoint with its measured widths, kept until something in it changes. */
    private static final class Measured {
        Waypoint source;
        Parts parts;
        long distance = -1;
        String name, detail, coordinates;
        int nameWidth, detailWidth, coordinatesWidth;
    }

    private static final class Candidate {
        Waypoint waypoint;
        double distance, vx, vy, depth;
        boolean selected;
    }

    private final List<Waypoint> nearby = new ArrayList<>();
    private final List<Candidate> pool = new ArrayList<>(), sorted = new ArrayList<>();
    private final Map<UUID, Measured> texts = new HashMap<>();
    private final List<Label> labels = new ArrayList<>(), spare = new ArrayList<>();
    private final List<int[]> taken = new ArrayList<>();
    private Workspace workspace;
    private String dimension = "";
    private Options options;
    private int revision = -1;
    private double cx, cy, cz;
    private long nanos;

    public List<Label> labels() {
        return labels;
    }

    public Options options() {
        return options;
    }

    /** Time the last update took, for the benchmark. */
    public long nanos() {
        return nanos;
    }

    public void clear() {
        labels.clear();
        nearby.clear();
        texts.clear();
        workspace = null;
        revision = -1;
    }

    /** @param selected may be null; @param measure width of a text in font pixels */
    public void update(Workspace ws, String dimension, Options o, UUID selected, Camera c, ToIntFunction<String> measure) {
        long start = System.nanoTime();
        spare.addAll(labels);
        labels.clear();
        WaypointIndex index = ws == null || !o.on ? null : ws.waypointIndex(dimension);
        if (index == null || index.size() == 0) {
            if (workspace != null) clear();
            options = o;
            nanos = System.nanoTime() - start;
            return;
        }
        collect(ws, index, dimension, o, c);
        project(o, c, selected);
        place(o, c, measure);
        nanos = System.nanoTime() - start;
    }

    private void collect(Workspace ws, WaypointIndex index, String dimension, Options o, Camera c) {
        double dx = c.x - cx, dy = c.y - cy, dz = c.z - cz;
        if (ws == workspace && ws.revision() == revision && dimension.equals(this.dimension) && o.equals(options)
                && dx * dx + dy * dy + dz * dz < SLACK * SLACK) return;
        boolean fresh = ws != workspace || ws.revision() != revision || !o.equals(options);
        workspace = ws;
        revision = ws.revision();
        this.dimension = dimension;
        options = o;
        cx = c.x;
        cy = c.y;
        cz = c.z;
        if (fresh) texts.clear();
        nearby.clear();
        // Single waypoints may ask for more than the general range
        index.near(c.x, c.z, Waypoint.MAX_RANGE, w -> {
            double range = range(w, o) + SLACK, x = w.x() + 0.5 - c.x, z = w.z() + 0.5 - c.z, y = w.y() - c.y;
            if (x * x + y * y + z * z <= range * range && ws.shown(w)) nearby.add(w);
        });
    }

    private static double range(Waypoint w, Options o) {
        return w.range() > 0 ? w.range() : o.range;
    }

    /** Fills {@link #sorted} with what is in view, most important first. */
    private void project(Options o, Camera c, UUID selected) {
        sorted.clear();
        for (int i = 0; i < nearby.size(); i++) {
            Waypoint w = nearby.get(i);
            double x = w.x() + 0.5 - c.x, y = w.y() + 1.1 - c.y, z = w.z() + 0.5 - c.z;
            double depth = x * c.fx + y * c.fy + z * c.fz;
            if (depth < 0.5) continue;
            double vx = x * c.rx + y * c.ry + z * c.rz, vy = x * c.ux + y * c.uy + z * c.uz;
            // A little past the edges, since labels are wider than their point
            if (Math.abs(vx) > depth * c.tanX * 1.15 || Math.abs(vy) > depth * c.tanY * 1.15) continue;
            double distance = Math.sqrt(x * x + y * y + z * z);
            if (distance > range(w, o) || distance < NEAR) continue;
            if (pool.size() <= sorted.size()) pool.add(new Candidate());
            Candidate n = pool.get(sorted.size());
            n.waypoint = w;
            n.distance = distance;
            n.vx = vx;
            n.vy = vy;
            n.depth = depth;
            n.selected = w.id().equals(selected);
            sorted.add(n);
        }
        sorted.sort(ORDER);
    }

    private static final Comparator<Candidate> ORDER = (a, b) -> a.selected != b.selected ? a.selected ? -1 : 1 : Double.compare(a.distance, b.distance);

    private void place(Options o, Camera c, ToIntFunction<String> measure) {
        taken.clear();
        // Whole screen pixels per font pixel, from the window and not the GUI scale: 2 at 1080p, 3 at 1440p, 4 or 5 at 2160p
        int font = Math.max(1, (int) Math.round(Math.min(c.height / 480.0, c.width / 640.0) * o.scale));
        for (int i = 0; i < sorted.size() && labels.size() < o.limit; i++) {
            Candidate n = sorted.get(i);
            Parts parts = switch (n.waypoint.detail()) {
                case DEFAULT -> o.parts;
                case COMPACT -> Parts.COMPACT;
                case STANDARD -> Parts.STANDARD;
                case DETAILED -> Parts.DETAILED;
            };
            // Whole pixels from the middle of the screen
            long sx = Math.round(n.vx / n.depth / c.tanX * c.width / 2), sy = Math.round(n.vy / n.depth / c.tanY * c.height / 2);
            Label l = spare.isEmpty() ? new Label() : spare.remove(spare.size() - 1);
            fill(l, n, parts, o, measure);
            if (!claim(l, sx, sy, font)) {
                l.name = l.detail = l.coordinates = "";
                l.icon = true;
                size(l, 0);
                if (!claim(l, sx, sy, font)) {
                    spare.add(l);
                    continue;
                }
            }
            double depth = Math.min(n.depth, c.far), perPixelX = depth * c.tanX * 2 / c.width, perPixelY = depth * c.tanY * 2 / c.height;
            double vx = sx * perPixelX, vy = sy * perPixelY;
            l.x = vx * c.rx + vy * c.ux + depth * c.fx;
            l.y = vx * c.ry + vy * c.uy + depth * c.fy;
            l.z = vx * c.rz + vy * c.uz + depth * c.fz;
            l.unit = perPixelY * font;
            double range = range(n.waypoint, o), from = range * Math.min(o.fadeStart, 0.99);
            l.alpha = (float) (smooth((range - n.distance) / (range - from)) * smooth((n.distance - NEAR) / (NEAR_FULL - NEAR)));
            l.waypoint = n.waypoint;
            l.selected = n.selected;
            labels.add(l);
        }
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private void fill(Label l, Candidate n, Parts p, Options o, ToIntFunction<String> measure) {
        Measured m = texts.computeIfAbsent(n.waypoint.id(), k -> new Measured());
        long shown = shownDistance(n.distance);
        if (m.source != n.waypoint || !p.equals(m.parts)) {
            m.source = n.waypoint;
            m.parts = p;
            m.distance = -1;
            m.name = p.name ? n.waypoint.name() : "";
            m.nameWidth = measure.applyAsInt(m.name);
            m.coordinates = p.coordinates && o.coordinatesAllowed ? n.waypoint.x() + " " + n.waypoint.y() + " " + n.waypoint.z() : "";
            m.coordinatesWidth = measure.applyAsInt(m.coordinates);
        }
        if (m.distance != shown) {
            m.distance = shown;
            m.detail = !p.distance ? "" : m.name.isEmpty() ? distance(shown) : " · " + distance(shown);
            m.detailWidth = measure.applyAsInt(m.detail);
        }
        l.icon = p.icon || m.name.isEmpty() && m.detail.isEmpty() && m.coordinates.isEmpty();
        l.name = m.name;
        l.detail = m.detail;
        l.coordinates = m.coordinates;
        l.nameWidth = m.nameWidth;
        size(l, Math.max(m.nameWidth + m.detailWidth, m.coordinatesWidth));
    }

    private static void size(Label l, int text) {
        int w = PAD * 2 + (l.icon ? ICON : 0) + (l.icon && text > 0 ? 3 : 0) + Math.max(0, text - 1);
        int h = l.twoLines() ? PAD * 2 + LINE + 7 : l.icon ? ICON + 4 : PAD * 2 + 7;
        l.left = -(w / 2);
        l.right = l.left + w;
        l.bottom = -CARET;
        l.top = l.bottom - h;
    }

    /** Takes the label's place on screen unless it is occupied. */
    private boolean claim(Label l, long sx, long sy, int font) {
        int gap = 2 * font;
        long x0 = sx + (long) l.left * font, x1 = sx + (long) l.right * font, y0 = -sy + (long) l.top * font, y1 = -sy + (long) l.bottom * font;
        for (int i = 0; i < taken.size(); i++) {
            int[] t = taken.get(i);
            if (x0 < t[2] + gap && x1 > t[0] - gap && y0 < t[3] + gap && y1 > t[1] - gap) return false;
        }
        taken.add(new int[] {(int) x0, (int) y0, (int) x1, (int) y1});
        return true;
    }

    private static long shownDistance(double d) {
        return d < 1000 ? Math.round(d) : Math.round(d / 100) * 100; // 1.2 km does not change every block
    }

    public static String distance(double blocks) {
        long d = shownDistance(blocks);
        return d < 1000 ? d + "m" : d < 10_000 ? d / 1000 + "." + d % 1000 / 100 + "km" : Math.round(d / 1000.0) + "km";
    }
}
