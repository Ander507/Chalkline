package dev.ander507.chalkline.geom;

import dev.ander507.chalkline.edit.WorldIndex;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Style;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Decides what to draw each frame. Cells near the camera keep their quads in GPU buffers; a buffer is only rebuilt when
 * something in its cell changed or it moved to another detail level. A frame without changes allocates next to nothing.
 */
public final class Scene {
    /** A GPU mesh and where its origin is in the world. Everything is blended and depth tested, nothing writes depth. */
    public record Draw(GpuMesh mesh, int quads, double x, double y, double z) { }

    /** Text facing the camera, centred on a world position. Must be depth tested. Background is 0 when there is none. */
    public record Label(double x, double y, double z, String text, int color, int background, boolean shadow, float scale, float alpha) { }

    @FunctionalInterface
    public interface Uploader {
        GpuMesh upload(Mesh mesh);
    }

    /**
     * What the meshes depend on is in the first line; changing it rebuilds them. The rest is read by the shader or per frame.
     *
     * @param lineWidth factor on every line; @param fadeStart share of the range at which marks begin to fade;
     * @param still dashes of animated routes do not move
     */
    public record Options(boolean join, boolean grid, float fillOpacity, float symbolSize,
                          boolean enabled, int range, double fadeStart, double lineWidth, boolean contrast, float symbolRange,
                          boolean labels, int labelRange, float labelScale, boolean labelsWhenLookingOnly, boolean still) {
        boolean sameMeshes(Options o) {
            return o != null && join == o.join && grid == o.grid && fillOpacity == o.fillOpacity && symbolSize == o.symbolSize;
        }
    }

    private static final long BUILD_BUDGET_NANOS = 1_500_000;
    private static final int MAX_LABELS = 96;

    private record LabelSpot(double x, double y, double z, Style style, String text) { }

    private static final class Entry {
        WorldIndex.Cell cell;
        GpuMesh gpu;
        int quads;
        int version = -1;
        List<LabelSpot> labels = List.of();
        Draw draw;
        double distance;
    }

    private final Mesh.Builder builder = new Mesh.Builder();
    private final MarkerMesher markers = new MarkerMesher(builder);
    private final RouteMesher routes = new RouteMesher(builder);
    private final Map<Long, Entry> entries = new HashMap<>();
    private final List<Entry> near = new ArrayList<>();
    private final List<Draw> draws = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();
    private final List<Entry> visible = new ArrayList<>();

    private Workspace workspace;
    private String dimension;
    private Options options;
    private int structure = -1;
    private int camX, camY, camZ;
    private int rebuilt;

    /**
     * Prepares one frame. Must run on the render thread, before the pass that draws.
     *
     * @param dx        camera direction, normalised
     * @param halfAngle half the diagonal field of view in radians; cells outside that cone are skipped
     */
    public void update(Workspace ws, String dim, Options opts, Function<Marker, MarkerMesher.Emphasis> emphasis,
                       double x, double y, double z, double dx, double dy, double dz, double halfAngle, Uploader uploader) {
        draws.clear();
        labels.clear();
        rebuilt = 0;
        if (ws == null || dim == null || !opts.enabled) return;
        if (ws != workspace || !dim.equals(dimension) || !opts.sameMeshes(options)) {
            close();
            workspace = ws;
            dimension = dim;
            markers.configure(opts.join, opts.grid, opts.fillOpacity, opts.symbolSize);
        }
        if (options != null && options.range != opts.range) structure = -1;
        options = opts;
        WorldIndex index = ws.index(dim);
        if (index == null) return;
        int cx = Cells.coord(x), cy = Cells.coord(y), cz = Cells.coord(z);
        if (structure != index.structureVersion() || cx != camX || cy != camY || cz != camZ) {
            structure = index.structureVersion();
            camX = cx;
            camY = cy;
            camZ = cz;
            gather(index);
        }

        visible.clear();
        double sin = Math.sin(Math.min(halfAngle, Math.PI / 2)), cos = Math.cos(Math.min(halfAngle, Math.PI / 2));
        for (int i = 0; i < near.size(); i++) {
            Entry e = near.get(i);
            double ex = (Cells.x(e.cell.key) + 0.5) * Cells.SIZE - x, ey = (Cells.y(e.cell.key) + 0.5) * Cells.SIZE - y, ez = (Cells.z(e.cell.key) + 0.5) * Cells.SIZE - z;
            double sq = ex * ex + ey * ey + ez * ez;
            e.distance = Math.sqrt(sq);
            if (e.distance - Cells.RADIUS > opts.range) continue;
            if (e.distance > Cells.RADIUS) { // Sphere against view cone
                double along = ex * dx + ey * dy + ez * dz, across = Math.sqrt(Math.max(0, sq - along * along));
                if (across * cos - along * sin > Cells.RADIUS) continue;
            }
            visible.add(e);
        }
        visible.sort((a, b) -> Double.compare(a.distance, b.distance));

        long deadline = 0;
        for (int i = 0; i < visible.size(); i++) {
            Entry e = visible.get(i);
            if (e.version == e.cell.version) continue;
            long now = System.nanoTime();
            if (deadline == 0) deadline = now + BUILD_BUDGET_NANOS;
            else if (now > deadline) break; // The rest keeps its old mesh and follows in the next frames
            rebuild(e, emphasis, uploader);
        }

        for (int i = visible.size() - 1; i >= 0; i--) {
            Entry e = visible.get(i);
            if (e.gpu == null) continue;
            if (e.draw == null) {
                e.draw = new Draw(e.gpu, e.quads, (double) Cells.x(e.cell.key) * Cells.SIZE, (double) Cells.y(e.cell.key) * Cells.SIZE,
                        (double) Cells.z(e.cell.key) * Cells.SIZE);
            }
            draws.add(e.draw);
        }
        if (opts.labels) collectLabels(opts, x, y, z, dx, dy, dz);
    }

    private static double fade(double distance, double range, double start) {
        double from = range * start;
        if (distance <= from || range <= from) return 1;
        return Math.max(0, 1 - (distance - from) / (range - from));
    }

    private void gather(WorldIndex index) {
        near.clear();
        double reach = options.range + 2 * Cells.RADIUS;
        int r = (int) Math.ceil(reach / Cells.SIZE);
        Map<Long, Entry> keep = new HashMap<>();
        if ((long) (2 * r + 1) * (2 * r + 1) * (2 * r + 1) < index.cells().size()) {
            for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
                WorldIndex.Cell c = index.cell(Cells.key(camX + x, camY + y, camZ + z));
                if (c != null) keep(c, keep);
            }
        } else {
            for (WorldIndex.Cell c : index.cells()) {
                if (Math.abs(Cells.x(c.key) - camX) <= r && Math.abs(Cells.y(c.key) - camY) <= r && Math.abs(Cells.z(c.key) - camZ) <= r) keep(c, keep);
            }
        }
        for (Entry e : entries.values()) free(e);
        entries.clear();
        entries.putAll(keep);
    }

    private void keep(WorldIndex.Cell c, Map<Long, Entry> keep) {
        Entry e = entries.remove(c.key);
        if (e == null) e = new Entry();
        if (e.cell != c) { // The cell vanished and came back; its version started over
            e.cell = c;
            e.version = -1;
        }
        keep.put(c.key, e);
        near.add(e);
    }

    private void rebuild(Entry e, Function<Marker, MarkerMesher.Emphasis> emphasis, Uploader uploader) {
        rebuilt++;
        free(e);
        e.version = e.cell.version;
        int cx = Cells.x(e.cell.key), cy = Cells.y(e.cell.key), cz = Cells.z(e.cell.key);
        builder.clear();
        List<LabelSpot> spots = new ArrayList<>();
        markers.begin((long) cx << Cells.SHIFT, (long) cy << Cells.SHIFT, (long) cz << Cells.SHIFT);
        for (Marker m : e.cell.markers.values()) {
            if (!workspace.shown(m)) continue;
            markers.add(m, emphasis.apply(m));
            if (!m.label().isEmpty()) spots.add(labelSpot(m));
        }
        WorldIndex index = workspace.index(dimension);
        markers.finish((x, y, z, out) -> {
            List<Marker> there = index.at(x, y, z);
            for (int i = 0; i < there.size(); i++) if (workspace.shown(there.get(i))) out.marker(there.get(i), emphasis.apply(there.get(i)));
        });
        for (Route r : e.cell.routes.values()) {
            if (!workspace.shown(r)) continue;
            routes.add(r, cx, cy, cz);
            routeLabels(r, cx, cy, cz, spots);
        }
        separate(spots);
        e.labels = spots;
        Mesh mesh = builder.build();
        if (mesh != null) {
            e.gpu = uploader.upload(mesh);
            e.quads = mesh.quads();
        }
    }

    static LabelSpot labelSpot(Marker m) {
        Face f = m.face();
        double x = m.x() + 0.5, y = m.y() + 0.5, z = m.z() + 0.5;
        if (m.type() == MarkerType.POINT) {
            x = m.x() + m.px() + f.dx * 0.15;
            y = m.y() + m.py() + (f == Face.DOWN ? -0.35 : 0.3);
            z = m.z() + m.pz() + f.dz * 0.15;
        } else {
            x = m.x() + (f.dx == 0 ? (m.box().x0() + m.box().x1()) / 2 : f.dx > 0 ? m.box().x1() + 0.25 : m.box().x0() - 0.25);
            z = m.z() + (f.dz == 0 ? (m.box().z0() + m.box().z1()) / 2 : f.dz > 0 ? m.box().z1() + 0.25 : m.box().z0() - 0.25);
            y = m.y() + (f == Face.DOWN ? m.box().y0() - 0.35 : f == Face.UP ? m.box().y1() + 0.4 : m.box().y1() + 0.05);
        }
        return new LabelSpot(x, y, z, m.style(), m.label());
    }

    private static void routeLabels(Route r, int cx, int cy, int cz, List<LabelSpot> out) {
        for (int i = 0; i < r.points().size(); i++) {
            Route.Point p = r.points().get(i);
            String text = p.label().isEmpty() ? r.numbered() ? Integer.toString(i + 1) : "" : r.numbered() ? (i + 1) + ". " + p.label() : p.label();
            if (text.isEmpty() || Cells.coord(p.x()) != cx || Cells.coord(p.y()) != cy || Cells.coord(p.z()) != cz) continue;
            out.add(new LabelSpot(p.x(), p.y() + 0.35, p.z(), ROUTE_LABEL, text));
        }
    }

    private static final Style ROUTE_LABEL = Style.of(dev.ander507.chalkline.model.Outline.PRECISION, dev.ander507.chalkline.model.Symbol.NONE, 0xF8FAFC).withLabel(0.9f, true, false);

    /** Stacks labels that would sit on top of each other. */
    private static void separate(List<LabelSpot> spots) {
        for (int i = 1; i < spots.size() && i < 256; i++) {
            LabelSpot s = spots.get(i);
            double y = s.y;
            for (int j = 0; j < i; j++) {
                LabelSpot o = spots.get(j);
                double ox = o.x - s.x, oz = o.z - s.z;
                if (ox * ox + oz * oz < 0.5 && Math.abs(o.y - y) < 0.3) {
                    y = o.y + 0.3;
                    j = -1; // Moving up may run into an earlier one
                    if (y - s.y > 6) break;
                }
            }
            if (y != s.y) spots.set(i, new LabelSpot(s.x, y, s.z, s.style, s.text));
        }
    }

    private void collectLabels(Options o, double x, double y, double z, double dx, double dy, double dz) {
        for (int i = 0; i < visible.size() && labels.size() < MAX_LABELS; i++) {
            Entry e = visible.get(i);
            if (e.distance - Cells.RADIUS > o.labelRange) break;
            for (int j = 0; j < e.labels.size() && labels.size() < MAX_LABELS; j++) {
                LabelSpot s = e.labels.get(j);
                double lx = s.x - x, ly = s.y - y, lz = s.z - z, dist = Math.sqrt(lx * lx + ly * ly + lz * lz);
                if (dist > o.labelRange) continue;
                double along = lx * dx + ly * dy + lz * dz;
                if (along < 0.1 || o.labelsWhenLookingOnly && along < dist * 0.985) continue;
                float alpha = (float) fade(dist, o.labelRange, 0.7);
                if (alpha < 0.1f) continue;
                Style st = s.style;
                // Labels grow a little with distance so they stay readable, but far less than perspective shrinks them
                float scale = st.labelScale() * o.labelScale * (float) Math.max(1, dist / 14);
                labels.add(new Label(s.x, s.y, s.z, s.text, st.textColor(), st.labelBackground() ? 0xB0101113 : 0, st.labelShadow(), scale, alpha));
            }
        }
    }

    /** The options of the current frame, for the values the shader needs. */
    public Options options() {
        return options;
    }

    public List<Draw> draws() {
        return draws;
    }

    public List<Label> labels() {
        return labels;
    }

    /** Cells rebuilt during the last frame, for tests and benchmarks. */
    public int rebuiltLastFrame() {
        return rebuilt;
    }

    public int cachedCells() {
        return entries.size();
    }

    private static void free(Entry e) {
        if (e.gpu != null) e.gpu.close();
        e.gpu = null;
        e.draw = null;
        e.quads = 0;
    }

    /** Frees all GPU memory and forgets the world. Call when leaving a world and when the graphics device goes away. */
    public void close() {
        for (Entry e : entries.values()) free(e);
        entries.clear();
        near.clear();
        visible.clear();
        draws.clear();
        labels.clear();
        structure = -1;
        workspace = null;
        dimension = null;
        options = null;
    }
}
