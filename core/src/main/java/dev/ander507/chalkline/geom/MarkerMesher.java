package dev.ander507.chalkline.geom;

import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.SymbolLook;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the markers of one cell into quads. Neighbouring marks with the same look become one shape: lines run only where
 * that shape ends or folds, straight runs become a single quad, and its surface is covered by as few rectangles as
 * possible. Only marked positions are ever looked at, never the world.
 *
 * <p>Usage: {@link #begin}, {@link #add} for every marker of the cell, {@link #finish}.
 */
public final class MarkerMesher {
    /** How a marker stands out while a sequence is running. */
    public enum Emphasis { NONE, CURRENT, UPCOMING, DONE }

    /** The markers at a block just outside the cell, so that shapes continue across the border. */
    @FunctionalInterface
    public interface Neighbours {
        void visit(int x, int y, int z, Visitor out);

        @FunctionalInterface
        interface Visitor {
            void marker(Marker m, Emphasis emphasis);
        }
    }

    /** Everything that has to match for two marks to join. {@code lx, ly, lz} keep layers apart that do not touch. */
    private record Look(Outline outline, int line, int fill, Box box, boolean temporary, Emphasis emphasis, int face, int lx, int ly, int lz) { }

    private static final int ANY = 0;
    private static final int FOLD = 0, INNER = 1, FLAT = 2, GRID = 3;
    private static final Face[] FACES = Face.ALL;
    private static final int OPPOSITE = 1; // Face ordinals come in pairs

    private final Mesh.Builder out;
    private boolean join = true, grid;
    private float fillOpacity = 1, symbolSize = 0.36f;

    private final Map<Look, Integer> ids = new HashMap<>();
    private Look[] looks = new Look[64];
    private final LongSet marked = new LongSet();
    private long[] blocks = new long[256];
    private int blockCount;
    private long[] lines = new long[1024];
    private int lineCount;
    private long[] faces = new long[1024];
    private int faceCount;
    private long bx, by, bz;

    public MarkerMesher(Mesh.Builder out) {
        this.out = out;
    }

    /** @param join false draws every block on its own; @param grid keeps faint lines between joined blocks */
    public void configure(boolean join, boolean grid, float fillOpacity, float symbolSize) {
        this.join = join;
        this.grid = grid;
        this.fillOpacity = fillOpacity;
        this.symbolSize = symbolSize;
    }

    /** The arguments are the world position of the cell's origin; vertices are relative to it to stay precise far from spawn. */
    public void begin(long bx, long by, long bz) {
        this.bx = bx;
        this.by = by;
        this.bz = bz;
        ids.clear();
        marked.clear();
        blockCount = lineCount = faceCount = 0;
    }

    public void add(Marker m, Emphasis emphasis) {
        Style s = m.style();
        int x = (int) (m.x() - bx), y = (int) (m.y() - by), z = (int) (m.z() - bz);
        if ((m.type() == MarkerType.BLOCK || m.type() == MarkerType.FACE) && s.outline() != Outline.MINIMAL) {
            int id = id(look(m, emphasis, x, y, z), true);
            long pos = pos(x, y, z);
            if (marked.add(key(id, pos))) {
                if (blockCount == blocks.length) blocks = Arrays.copyOf(blocks, blockCount * 2);
                blocks[blockCount++] = key(id, pos);
            }
            if (m.type() == MarkerType.BLOCK && m.box().equals(Box.FULL)) marked.add(key(ANY, pos));
        }
        symbols(m, emphasis, x, y, z);
    }

    private Look look(Marker m, Emphasis e, int x, int y, int z) {
        Style s = m.style();
        Box b = m.box();
        boolean face = m.type() == MarkerType.FACE, alone = !join && s.outline() != Outline.CONTOUR;
        Face f = m.face();
        // A different layer number on an axis the marks do not fill keeps them from joining along it
        boolean kx = alone || b.x0() != 0 || b.x1() != 1 || face && f.dx != 0;
        boolean ky = alone || b.y0() != 0 || b.y1() != 1 || face && f.dy != 0;
        boolean kz = alone || b.z0() != 0 || b.z1() != 1 || face && f.dz != 0;
        return new Look(s.outline(), s.lineColor(), s.outline().filled() ? s.fillColor() : 0, b, m.expiry().temporary(), e,
                face ? f.ordinal() : -1, kx ? x : 99, ky ? y : 99, kz ? z : 99);
    }

    private int id(Look l, boolean create) {
        Integer id = ids.get(l);
        if (id != null || !create) return id == null ? -1 : id;
        int n = ids.size() + 1; // 0 is ANY
        if (n >= looks.length) looks = Arrays.copyOf(looks, n * 2);
        looks[n] = l;
        ids.put(l, n);
        return n;
    }

    // Positions run from -1 to 32 on each axis
    private static long pos(int x, int y, int z) {
        return (long) (y + 1) << 12 | (long) (z + 1) << 6 | (x + 1);
    }

    private static long key(int id, long pos) {
        return (long) id << 18 | pos;
    }

    private boolean has(int id, int x, int y, int z) {
        return marked.contains(key(id, pos(x, y, z)));
    }

    public void finish(Neighbours neighbours) {
        if (neighbours != null) border(neighbours);
        for (int i = 0; i < blockCount; i++) {
            int id = (int) (blocks[i] >>> 18), x = (int) (blocks[i] & 63) - 1, z = (int) (blocks[i] >> 6 & 63) - 1, y = (int) (blocks[i] >> 12 & 63) - 1;
            Look l = looks[id];
            if (l.face >= 0) flatMark(id, l, x, y, z);
            else blockMark(id, l, x, y, z);
        }
        surfaces();
        contours();
    }

    private void border(Neighbours neighbours) {
        int own = blockCount;
        LongSet asked = new LongSet();
        int[] at = new int[3];
        Neighbours.Visitor visitor = (m, e) -> {
            if (m.type() != MarkerType.BLOCK && m.type() != MarkerType.FACE || m.style().outline() == Outline.MINIMAL) return;
            long p = pos(at[0], at[1], at[2]);
            int id = id(look(m, e, at[0], at[1], at[2]), false);
            if (id > 0) marked.add(key(id, p));
            if (m.type() == MarkerType.BLOCK && m.box().equals(Box.FULL)) marked.add(key(ANY, p));
        };
        for (int i = 0; i < own; i++) {
            int x = (int) (blocks[i] & 63) - 1, z = (int) (blocks[i] >> 6 & 63) - 1, y = (int) (blocks[i] >> 12 & 63) - 1;
            if (x > 0 && x < 31 && y > 0 && y < 31 && z > 0 && z < 31) continue;
            for (int n = 0; n < 27; n++) {
                int nx = x + n % 3 - 1, ny = y + n / 9 - 1, nz = z + n / 3 % 3 - 1;
                if (nx >= 0 && nx < 32 && ny >= 0 && ny < 32 && nz >= 0 && nz < 32 || !asked.add(pos(nx, ny, nz))) continue;
                at[0] = nx;
                at[1] = ny;
                at[2] = nz;
                neighbours.visit((int) (bx + nx), (int) (by + ny), (int) (bz + nz), visitor);
            }
        }
    }

    // ---- Which edges and faces to draw ----

    private void flatMark(int id, Look l, int x, int y, int z) {
        Face f = FACES[l.face];
        if (l.fill != 0) face(id, f, x, y, z);
        if (l.outline == Outline.SURFACE && l.fill == 0) return;
        for (Face side : FACES) {
            if (side.ordinal() >> 1 == f.ordinal() >> 1) continue;
            if (!has(id, x + side.dx, y + side.dy, z + side.dz)) line(id, FLAT, f, FACES[side.ordinal() ^ OPPOSITE], x, y, z);
            else if (grid && (side.ordinal() & 1) == 1) line(id, GRID, f, side, x, y, z);
        }
    }

    private void blockMark(int id, Look l, int x, int y, int z) {
        boolean full = l.box.equals(Box.FULL);
        if (l.fill != 0) {
            for (Face f : FACES) {
                int nx = x + f.dx, ny = y + f.dy, nz = z + f.dz;
                if (!has(id, nx, ny, nz) && !(full && has(ANY, nx, ny, nz))) face(id, f, x, y, z);
            }
        }
        for (int i = 0; i < 6; i++) {
            Face b = FACES[i];
            boolean nb = has(id, x + b.dx, y + b.dy, z + b.dz);
            for (int j = (i | 1) + 1; j < 6; j++) {
                Face c = FACES[j];
                boolean nc = has(id, x + c.dx, y + c.dy, z + c.dz);
                boolean nd = has(id, x + b.dx + c.dx, y + b.dy + c.dy, z + b.dz + c.dz);
                if (!nb && !nc) {
                    // The shape ends here. Next to a differently marked block only the visible side gets a line, on its own half
                    boolean ob = full && has(ANY, x + b.dx, y + b.dy, z + b.dz), oc = full && has(ANY, x + c.dx, y + c.dy, z + c.dz);
                    if (!ob && !oc) line(id, FOLD, b, FACES[j ^ OPPOSITE], x, y, z);
                    else if (!oc) line(id, FLAT, c, FACES[i ^ OPPOSITE], x, y, z);
                    else if (!ob) line(id, FLAT, b, FACES[j ^ OPPOSITE], x, y, z);
                } else if (nb && nc) {
                    if (!nd) line(id, INNER, c, b, x, y, z);
                } else if (grid && !nd) {
                    Face top = nb ? c : b, along = nb ? b : c;
                    if ((along.ordinal() & 1) == 1) line(id, GRID, top, along, x, y, z);
                }
            }
        }
    }

    private void face(int id, Face f, int x, int y, int z) {
        int plane = f.dx != 0 ? x : f.dy != 0 ? y : z, u = f.dx != 0 ? z : x, v = f.dy != 0 ? z : y;
        if (faceCount == faces.length) faces = Arrays.copyOf(faces, faceCount * 2);
        faces[faceCount++] = (long) id << 18 | (long) f.ordinal() << 15 | plane << 10 | v << 5 | u;
    }

    /** @param into from the edge along the face with the given normal */
    private void line(int id, int kind, Face normal, Face into, int x, int y, int z) {
        int axis = 3 - axis(normal) - axis(into);
        int along = axis == 0 ? x : axis == 1 ? y : z, p = axis == 0 ? y : x, q = axis == 2 ? y : z;
        if (lineCount == lines.length) lines = Arrays.copyOf(lines, lineCount * 2);
        lines[lineCount++] = (long) id << 23 | (long) kind << 21 | (long) normal.ordinal() << 18 | (long) into.ordinal() << 15 | p << 10 | q << 5 | along;
    }

    private static int axis(Face f) {
        return f.dx != 0 ? 0 : f.dy != 0 ? 1 : 2;
    }

    // ---- Surfaces ----

    private final int[] openU0 = new int[32], openU1 = new int[32], openV = new int[32];

    /** Covers each plane with rectangles: runs along u first, then equal runs in following rows are stacked. */
    private void surfaces() {
        Arrays.sort(faces, 0, faceCount);
        int open = 0;
        long plane = -1;
        for (int i = 0; i < faceCount; ) {
            long k = faces[i];
            int j = i + 1;
            while (j < faceCount && faces[j] == k + (j - i) && (faces[j] >> 5) == (k >> 5)) j++;
            int u0 = (int) (k & 31), u1 = u0 + (j - i), v = (int) (k >> 5 & 31);
            if (k >> 10 != plane) {
                for (int o = 0; o < open; o++) surface(plane, openU0[o], openU1[o], openV[o], openEnd[o]);
                open = 0;
                plane = k >> 10;
            }
            open = stack(plane, open, u0, u1, v);
            i = j;
        }
        for (int o = 0; o < open; o++) surface(plane, openU0[o], openU1[o], openV[o], openEnd[o]);
    }

    private final int[] openEnd = new int[32];

    private int stack(long plane, int open, int u0, int u1, int v) {
        int kept = 0;
        boolean placed = false;
        for (int o = 0; o < open; o++) {
            boolean grows = !placed && openEnd[o] == v && openU0[o] == u0 && openU1[o] == u1;
            if (grows) {
                openEnd[o] = v + 1;
                placed = true;
            } else if (openEnd[o] < v) {
                surface(plane, openU0[o], openU1[o], openV[o], openEnd[o]);
                continue;
            }
            openU0[kept] = openU0[o];
            openU1[kept] = openU1[o];
            openV[kept] = openV[o];
            openEnd[kept++] = openEnd[o];
        }
        if (!placed) {
            openU0[kept] = u0;
            openU1[kept] = u1;
            openV[kept] = v;
            openEnd[kept++] = v + 1;
        }
        return kept;
    }

    private void surface(long key, int u0, int u1, int v0, int v1) {
        Look l = looks[(int) (key >>> 8)];
        Face f = FACES[(int) (key >> 5 & 7)];
        int c = Colors.scaleAlpha(l.fill, fillOpacity * strength(l.emphasis));
        if (c >>> 24 == 0) return;
        Box b = l.box;
        int plane = (int) (key & 31);
        out.quad(Mesh.FILL, c);
        for (int i = 0; i < 4; i++) {
            double u = i == 0 || i == 3 ? u0 : u1, v = i < 2 ? v0 : v1;
            boolean hu = i == 1 || i == 2, hv = i >= 2;
            double x, y, z;
            if (f.dx != 0) {
                x = plane + side(b, f);
                z = hu ? u - 1 + b.z1() : u + b.z0();
                y = hv ? v - 1 + b.y1() : v + b.y0();
            } else if (f.dy != 0) {
                y = plane + side(b, f);
                x = hu ? u - 1 + b.x1() : u + b.x0();
                z = hv ? v - 1 + b.z1() : v + b.z0();
            } else {
                z = plane + side(b, f);
                x = hu ? u - 1 + b.x1() : u + b.x0();
                y = hv ? v - 1 + b.y1() : v + b.y0();
            }
            out.vertex(x, y, z, 0, 0, 0, 0);
        }
    }

    private static double side(Box b, Face f) {
        return switch (f) {
            case DOWN -> b.y0();
            case UP -> b.y1();
            case NORTH -> b.z0();
            case SOUTH -> b.z1();
            case WEST -> b.x0();
            case EAST -> b.x1();
        };
    }

    private static float strength(Emphasis e) {
        return e == Emphasis.DONE ? 0.3f : e == Emphasis.UPCOMING ? 0.7f : 1;
    }

    // ---- Lines ----

    private void contours() {
        Arrays.sort(lines, 0, lineCount);
        for (int i = 0; i < lineCount; ) {
            long k = lines[i];
            int j = i + 1;
            while (j < lineCount && lines[j] == k + (j - i) && lines[j] >> 5 == k >> 5) j++;
            contour(k, j - i);
            i = j;
        }
    }

    private void contour(long k, int length) {
        int id = (int) (k >>> 23), kind = (int) (k >> 21 & 3), from = (int) (k & 31), p = (int) (k >> 10 & 31), q = (int) (k >> 5 & 31);
        Face normal = FACES[(int) (k >> 18 & 7)], into = FACES[(int) (k >> 15 & 7)];
        Look l = looks[id];
        Box b = l.box;
        int axis = 3 - axis(normal) - axis(into);
        // Which corner of the block the edge is at
        Face away = kind == FOLD || kind == FLAT ? FACES[into.ordinal() ^ OPPOSITE] : into;
        double[] a = new double[3];
        a[axis == 0 ? 1 : 0] = p;
        a[axis == 2 ? 1 : 2] = q;
        a[axis(normal)] += side(b, normal);
        a[axis(away)] += side(b, away);
        a[axis] = from + (axis == 0 ? b.x0() : axis == 1 ? b.y0() : b.z0());
        double end = from + length - 1 + (axis == 0 ? b.x1() : axis == 1 ? b.y1() : b.z1());

        float width = switch (l.outline) {
            case PRECISION, DASHED -> 2f;
            case BRACKETS, HYBRID -> 2.5f;
            case SURFACE -> 1.6f;
            case CONTOUR -> 2.1f;
            default -> 1.6f;
        };
        float opacity = strength(l.emphasis);
        if (l.emphasis == Emphasis.CURRENT) width += 0.6f;
        if (kind == GRID) {
            width = 1;
            opacity *= 0.3f;
        }
        int c = Colors.scaleAlpha(l.line, opacity);
        if (c >>> 24 == 0) return;
        int pattern = kind == GRID ? Mesh.SOLID : l.outline == Outline.CHALK ? Mesh.CHALK : l.outline == Outline.DASHED ? Mesh.DASHED
                : l.temporary && l.outline != Outline.BRACKETS && l.outline != Outline.HYBRID ? Mesh.OPEN : Mesh.SOLID;
        float v = pattern * 64 + width;
        boolean brackets = kind != GRID && (l.outline == Outline.BRACKETS || l.outline == Outline.HYBRID);
        boolean startsHere = !continues(id, kind, normal, into, axis, p, q, from - 1);
        boolean endsHere = !continues(id, kind, normal, into, axis, p, q, from + length);
        int cornerA = startsHere && kind != GRID ? corner(id, kind, normal, into, axis, p, q, from, -1) : 0;
        int cornerB = endsHere && kind != GRID ? corner(id, kind, normal, into, axis, p, q, from + length - 1, 1) : 0;
        double lo = a[axis];
        if (brackets) {
            double total = end - lo, arm = startsHere && endsHere ? Math.min(total * 0.2, 0.4) : 0.4;
            if (l.temporary) arm *= 0.6;
            // Between the brackets of a joined shape a faint line shows which blocks belong together
            double open = lo + (startsHere ? arm : 0), close = end - (endsHere ? arm : 0);
            if ((length > 1 || !startsHere || !endsHere) && close > open) {
                strokes(kind, normal, into, axis, a, open, close, Colors.scaleAlpha(c, 0.6f), 1.7f, 0, 0);
            }
            if (startsHere) strokes(kind, normal, into, axis, a, lo, lo + arm, c, v, cornerA, 0);
            if (endsHere) strokes(kind, normal, into, axis, a, end - arm, end, c, v, 0, cornerB);
        } else {
            strokes(kind, normal, into, axis, a, lo, end, c, v, cornerA, cornerB);
        }
    }

    /** Whether the same edge goes on in the next cell. Inside the cell the run would simply have been longer. */
    private boolean continues(int id, int kind, Face normal, Face into, int axis, int p, int q, int along) {
        if (along >= 0 && along < 32) return false;
        int x = axis == 0 ? along : p, y = axis == 1 ? along : axis == 0 ? p : q, z = axis == 2 ? along : q;
        if (!has(id, x, y, z)) return false;
        Face away = kind == FOLD || kind == FLAT ? FACES[into.ordinal() ^ OPPOSITE] : into;
        boolean side = has(id, x + away.dx, y + away.dy, z + away.dz);
        if (looks[id].face >= 0) return !side;
        boolean above = has(id, x + normal.dx, y + normal.dy, z + normal.dz);
        return switch (kind) {
            case INNER -> side && above && !has(id, x + away.dx + normal.dx, y + away.dy + normal.dy, z + away.dz + normal.dz);
            case GRID -> side && !above;
            default -> !side && !above;
        };
    }

    private void strokes(int kind, Face normal, Face into, int axis, double[] a, double from, double to, int c, float v, int cornerA, int cornerB) {
        Face back = FACES[into.ordinal() ^ OPPOSITE];
        int first = flags(normal, into, axis), firstOut = flags(normal, back, axis);
        if (kind == FLAT) {
            int f = first | second(first) | Mesh.INSET;
            stroke(axis, a, from, to, c, v, f, f | Mesh.OUTER, cornerA & 0xFFFF, cornerB & 0xFFFF);
        } else if (kind == GRID) {
            stroke(axis, a, from, to, c, v, first | second(first) | Mesh.OUTER, firstOut | second(firstOut) | Mesh.OUTER, 0, 0);
        } else {
            // Two halves, one in each face. A half whose face looks away continues the other face's plane instead.
            Face other = kind == FOLD ? back : into, otherInto = kind == FOLD ? FACES[normal.ordinal() ^ OPPOSITE] : normal;
            int f1 = first | second(flags(other, FACES[otherInto.ordinal() ^ OPPOSITE], axis));
            int f2 = flags(other, otherInto, axis) | second(firstOut);
            stroke(axis, a, from, to, c, v, f1, f1 | Mesh.OUTER, cornerA & 0xFFFF, cornerB & 0xFFFF);
            stroke(axis, a, from, to, c, v, f2, f2 | Mesh.OUTER, cornerA >>> 16, cornerB >>> 16);
        }
    }

    /**
     * How the two ribbons of an edge end, one in each half of the result. Lying in its face, a ribbon already meets the
     * next one where the outline turns outwards; only where it turns inwards does it have to reach on to close the corner.
     */
    private int corner(int id, int kind, Face normal, Face into, int axis, int p, int q, int last, int step) {
        if (kind == INNER) return Mesh.CORNER | Mesh.CORNER << 16;
        Face back = FACES[into.ordinal() ^ OPPOSITE];
        int one = inwards(id, normal, back, axis, p, q, last + step) ? Mesh.CORNER : Mesh.CORNER | Mesh.AWAY_ONLY;
        int two = kind == FOLD && inwards(id, back, normal, axis, p, q, last + step) ? Mesh.CORNER : Mesh.CORNER | Mesh.AWAY_ONLY;
        return one | two << 16;
    }

    private boolean inwards(int id, Face normal, Face across, int axis, int p, int q, int along) {
        int x = axis == 0 ? along : p, y = axis == 1 ? along : axis == 0 ? p : q, z = axis == 2 ? along : q;
        return exposed(id, normal, x, y, z) && exposed(id, normal, x + across.dx, y + across.dy, z + across.dz);
    }

    private boolean exposed(int id, Face normal, int x, int y, int z) {
        return has(id, x, y, z) && (looks[id].face >= 0 || !has(id, x + normal.dx, y + normal.dy, z + normal.dz));
    }

    /** Normal and side bits for a ribbon lying in the face with this normal and growing the given way. */
    private static int flags(Face normal, Face way, int axis) {
        int tx = axis == 0 ? 1 : 0, ty = axis == 1 ? 1 : 0, tz = axis == 2 ? 1 : 0;
        int cx = normal.dy * tz - normal.dz * ty, cy = normal.dz * tx - normal.dx * tz, cz = normal.dx * ty - normal.dy * tx;
        return normal.ordinal() << 6 | (cx * way.dx + cy * way.dy + cz * way.dz > 0 ? Mesh.SIDE_1 : 0);
    }

    private static int second(int flags) {
        return (flags >> 6 & 7) << 9 | ((flags & Mesh.SIDE_1) != 0 ? Mesh.SIDE_2 : 0);
    }

    private static final int[] AXIS = {Mesh.direction(1, 0, 0), Mesh.direction(0, 1, 0), Mesh.direction(0, 0, 1)};

    private void stroke(int axis, double[] a, double from, double to, int c, float v, int one, int two, int cornerA, int cornerB) {
        out.quad(Mesh.LINE, c);
        int near = cornerA, far = Mesh.FAR_END | cornerB;
        for (int i = 0; i < 4; i++) {
            boolean end = i == 1 || i == 2;
            a[axis] = end ? to : from;
            out.vertex(a[0], a[1], a[2], (float) a[axis], v, AXIS[axis], (i < 2 ? one : two) | (end ? far : near));
        }
    }

    // ---- Symbols, numbers and points ----

    private void symbols(Marker m, Emphasis emphasis, int x, int y, int z) {
        Style s = m.style();
        SymbolLook look = s.look();
        int c = Colors.scaleAlpha(s.symbolColor(), strength(emphasis));
        if (c >>> 24 == 0) return;
        if (m.type() == MarkerType.POINT) {
            double r = s.pointSize() / 2 * 1.3;
            shape(m.face(), x + m.px(), y + m.py(), z + m.pz(), r, s.point().ordinal(), c);
            return;
        }
        boolean number = m.type() == MarkerType.NUMBER, minimal = s.outline() == Outline.MINIMAL;
        Symbol symbol = s.symbol() == Symbol.NONE && m.type() == MarkerType.SYMBOL ? Symbol.CROSS : s.symbol();
        if (!number && symbol == Symbol.NONE && !(minimal && (m.type() == MarkerType.BLOCK || m.type() == MarkerType.FACE))) return;
        for (Face f : FACES) {
            if (!look.on(f, m.face())) continue;
            onFace(m.box(), f, x, y, z);
            double side = Math.min(width, height), size = side * symbolSize;
            if (m.type() == MarkerType.SYMBOL || number) size *= 1.2;
            double u = width / 2, v = height / 2;
            if (look.corner()) {
                size *= 0.6;
                u = width - size * 0.5 - side * 0.09;
                v = size * 0.5 + side * 0.09;
            }
            if (!number && symbol == Symbol.NONE) {
                shape(f, faceX(u, v), faceY(u, v), faceZ(u, v), side * 0.08, 0, c);
                continue;
            }
            int ink = c;
            if (look.badge() != SymbolLook.Badge.PLAIN) {
                double h = size * 0.5 + side * 0.05;
                if (look.badge() == SymbolLook.Badge.FILLED) {
                    rect(u - h, v - h, u + h, v + h, c);
                    ink = Colors.contrast(c) & 0xFFFFFF | c & 0xFF000000;
                } else {
                    frame(f, u - h, v - h, u + h, v + h, c, emphasis == Emphasis.CURRENT ? 2f : 1.3f);
                }
                size *= 0.82;
            }
            if (number) number(m.number(), u, v, size, ink);
            else glyph(Glyphs.cell(symbol.name()), u, v, size, ink, symbol == Symbol.ARROW ? m.rotation() : 0);
        }
    }

    // The current face; u runs right and v down as seen when looking straight at it
    private Face face = Face.UP;
    private double left, top, plane, width, height, fx, fy, fz;

    private void onFace(Box b, Face f, int x, int y, int z) {
        face = f;
        plane = side(b, f);
        fx = x;
        fy = y;
        fz = z;
        width = f.dx != 0 ? b.z1() - b.z0() : b.x1() - b.x0();
        height = f.dy != 0 ? b.z1() - b.z0() : b.y1() - b.y0();
        left = switch (f) {
            case UP, DOWN, SOUTH -> b.x0();
            case NORTH -> b.x1();
            case WEST -> b.z0();
            case EAST -> b.z1();
        };
        top = f == Face.UP ? b.z0() : f == Face.DOWN ? b.z1() : b.y1();
    }

    private double faceX(double u, double v) {
        return fx + (face.dx != 0 ? plane : face == Face.NORTH ? left - u : left + u);
    }

    private double faceY(double u, double v) {
        return fy + (face.dy != 0 ? plane : top - v);
    }

    private double faceZ(double u, double v) {
        return fz + switch (face) {
            case UP -> top + v;
            case DOWN -> top - v;
            case WEST -> left + u;
            case EAST -> left - u;
            default -> plane;
        };
    }

    private void corner(double u, double v, float s, float t, int info, int flags) {
        out.vertex(faceX(u, v), faceY(u, v), faceZ(u, v), s, t, info, flags);
    }

    private void rect(double u0, double v0, double u1, double v1, int c) {
        out.quad(Mesh.SHAPE, c);
        corner(u0, v0, -1, -1, SQUARE, 0);
        corner(u0, v1, -1, 1, SQUARE, 0);
        corner(u1, v1, 1, 1, SQUARE, 0);
        corner(u1, v0, 1, -1, SQUARE, 0);
    }

    private static final int SQUARE = 6;

    private void frame(Face f, double u0, double v0, double u1, double v1, int c, float px) {
        double[] a = new double[3];
        for (int i = 0; i < 4; i++) {
            boolean across = i < 2; // Top and bottom, then left and right
            double au = i == 3 ? u1 : u0, av = i == 1 ? v1 : v0, bu = i == 2 ? u0 : u1, bv = i == 0 ? v0 : v1;
            double x0 = faceX(au, av), y0 = faceY(au, av), z0 = faceZ(au, av), x1 = faceX(bu, bv), y1 = faceY(bu, bv), z1 = faceZ(bu, bv);
            int axis = Math.abs(x1 - x0) > 1e-6 ? 0 : Math.abs(y1 - y0) > 1e-6 ? 1 : 2;
            a[0] = x0;
            a[1] = y0;
            a[2] = z0;
            double p = a[axis], q = axis == 0 ? x1 : axis == 1 ? y1 : z1;
            int g = f.ordinal() << 6, h = g | Mesh.SIDE_1;
            stroke(axis, a, Math.min(p, q), Math.max(p, q), c, px, g | second(g) | Mesh.OUTER, h | second(h) | Mesh.OUTER, Mesh.CORNER, Mesh.CORNER);
        }
    }

    /** @param size of the twelve pixels the art is drawn on; the quad is a little larger to leave room for the shadow */
    private void glyph(int cell, double cu, double cv, double size, int c, int turns) {
        if (cell < 0) return;
        float s = cell % Glyphs.COLUMNS * Glyphs.CELL, t = cell / Glyphs.COLUMNS * Glyphs.CELL;
        double h = size / Glyphs.SIZE * (Glyphs.CELL / 2.0 - 0.5);
        out.quad(Mesh.SYMBOL, c);
        for (int i = 0; i < 4; i++) {
            double u = i < 2 ? -h : h, v = i == 1 || i == 2 ? h : -h;
            float gs = i < 2 ? 0.5f : Glyphs.CELL - 0.5f, gt = i == 1 || i == 2 ? Glyphs.CELL - 0.5f : 0.5f;
            for (int r = 0; r < (turns & 3); r++) {
                double keep = u;
                u = -v;
                v = keep;
            }
            corner(cu + u, cv + v, s + gs, t + gt, 0, 0);
        }
    }

    private void number(int n, double cu, double cv, double size, int c) {
        String digits = Integer.toString(Math.max(0, n));
        double unit = size / Glyphs.SIZE * (digits.length() == 3 ? 0.8 : 1.1), step = 7 * unit, start = cu - step * (digits.length() - 1) / 2;
        for (int i = 0; i < digits.length(); i++) glyph(Glyphs.cell("DIGIT_" + digits.charAt(i)), start + i * step, cv, unit * Glyphs.SIZE, c, 0);
    }

    private void shape(Face f, double x, double y, double z, double r, int id, int c) {
        Shapes.quad(out, f, x, y, z, r, id, c);
    }

    /** Open addressing set of non-negative longs. */
    private static final class LongSet {
        private long[] table = new long[1024];
        private int size;

        LongSet() {
            Arrays.fill(table, -1);
        }

        void clear() {
            if (size == 0) return;
            if (table.length > 1 << 16) table = new long[1024];
            Arrays.fill(table, -1);
            size = 0;
        }

        private int slot(long k) {
            long h = k * 0x9E3779B97F4A7C15L;
            int i = (int) (h >>> 32) & table.length - 1;
            while (table[i] != -1 && table[i] != k) i = i + 1 & table.length - 1;
            return i;
        }

        boolean contains(long k) {
            return table[slot(k)] == k;
        }

        boolean add(long k) {
            int i = slot(k);
            if (table[i] == k) return false;
            table[i] = k;
            if (++size * 2 > table.length) {
                long[] old = table;
                table = new long[old.length * 2];
                Arrays.fill(table, -1);
                for (long v : old) if (v != -1) table[slot(v)] = v;
            }
            return true;
        }
    }
}
