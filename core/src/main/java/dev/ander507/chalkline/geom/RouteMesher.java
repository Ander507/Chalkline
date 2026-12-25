package dev.ander507.chalkline.geom;

import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.RouteStyle;

/** Draws the part of a route that lies inside one cell. */
public final class RouteMesher {
    /** Longer segments are not drawn. Hand-placed points are never this far apart; broken imports might be. */
    public static final double MAX_SEGMENT = 512;

    private static final double CHEVRON_STEP = 0.5, ARROW_STEP = 1.5;
    /** Free space around a point, so its marker and the connection do not run into each other. */
    private static final double GAP = 0.16;

    private final Mesh.Builder out;
    private final double[] range = new double[2];
    private double ax, ay, az, dx, dy, dz;

    public RouteMesher(Mesh.Builder out) {
        this.out = out;
    }

    public static boolean drawable(Route.Point a, Route.Point b) {
        double x = b.x() - a.x(), y = b.y() - a.y(), z = b.z() - a.z();
        double sq = x * x + y * y + z * z;
        return sq > 1e-6 && sq <= MAX_SEGMENT * MAX_SEGMENT;
    }

    public void add(Route r, int cx, int cy, int cz) {
        double bx = (double) cx * Cells.SIZE, by = (double) cy * Cells.SIZE, bz = (double) cz * Cells.SIZE;
        double size = 0.085 + 0.02 * r.thickness();
        for (int i = 0; i < r.points().size(); i++) {
            Route.Point p = r.points().get(i);
            if (Cells.coord(p.x()) == cx && Cells.coord(p.y()) == cy && Cells.coord(p.z()) == cz) {
                // The first point is filled, so the direction is clear even without arrows
                Shapes.quad(out, Face.UP, p.x() - bx, p.y() - by, p.z() - bz, size, i == 0 ? Shapes.DOT : Shapes.WAYPOINT, r.color());
            }
        }
        if (r.style() == RouteStyle.POINTS) return;
        for (int s = 0; s < r.segments(); s++) {
            Route.Point a = r.points().get(s), b = r.segmentEnd(s);
            if (!drawable(a, b) || !clip(a, b, bx, by, bz, range)) continue;
            dx = b.x() - a.x();
            dy = b.y() - a.y();
            dz = b.z() - a.z();
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            dx /= len;
            dy /= len;
            dz /= len;
            ax = a.x() - bx;
            ay = a.y() - by;
            az = a.z() - bz;
            double from = Math.max(range[0] * len, Math.min(GAP, len / 4)), to = Math.min(range[1] * len, len - Math.min(GAP, len / 4));
            if (to > from) segment(r, from, to, Math.min(GAP, len / 4), len - Math.min(GAP, len / 4));
        }
    }

    private void segment(Route r, double from, double to, double start, double end) {
        double reach = 0.075 + 0.02 * r.thickness();
        if (r.style() != RouteStyle.CHEVRONS) {
            int pattern = r.style() == RouteStyle.DASHED ? Mesh.DASHED : r.style() == RouteStyle.DOTTED ? Mesh.DOTTED : Mesh.SOLID;
            line(from, to, start, pattern * 64 + 1.3f + 0.5f * r.thickness(), r.color());
        }
        if (r.style() == RouteStyle.CHEVRONS) strip(from, to, start, end, CHEVRON_STEP, reach, 0, r);
        else if (r.style() == RouteStyle.ARROWS) strip(from, to, start, end, ARROW_STEP, reach * 0.75, 1, r);
    }

    private void line(double from, double to, double start, float v, int c) {
        boolean flat = Math.abs(dy) < 0.9;
        int t = Mesh.direction(dx, dy, dz);
        // Lies flat when it can; a steep segment turns towards the camera
        int up = Face.UP.ordinal() << 6 | Face.UP.ordinal() << 9;
        out.quad(flat && Math.abs(dy) < 0.02 ? Mesh.LINE : Mesh.FREE_LINE, c);
        for (int i = 0; i < 4; i++) {
            double at = i == 1 || i == 2 ? to : from;
            out.vertex(ax + dx * at, ay + dy * at, az + dz * at, (float) (at - start), v, t,
                    up | Mesh.OUTER | (i < 2 ? 0 : Mesh.SIDE_1 | Mesh.SIDE_2) | (i == 1 || i == 2 ? Mesh.FAR_END : 0));
        }
    }

    /** Evenly spaced marks: the step is stretched a little so that a whole number fits between two points. */
    private void strip(double from, double to, double start, double end, double wanted, double half, int pattern, Route r) {
        double step = (end - start) / Math.max(1, Math.round((end - start) / wanted));
        double h = Math.sqrt(dx * dx + dz * dz), ux = h < 1e-4 ? 1 : -dz / h, uz = h < 1e-4 ? 0 : dx / h;
        int info = pattern | (int) Math.min(8000, Math.round(step / half * 256)) << 2, flags = r.animated() ? Mesh.ANIMATED : 0;
        out.quad(Mesh.STRIP, r.color());
        for (int i = 0; i < 4; i++) {
            double at = i == 1 || i == 2 ? to : from, side = i < 2 ? -half : half;
            out.vertex(ax + dx * at + ux * side, ay + dy * at, az + dz * at + uz * side, (float) ((at - start) / step), i < 2 ? -1 : 1, info, flags);
        }
    }

    /** Clips segment a-b to the cell. Writes the 0..1 range and returns false when nothing is left. */
    static boolean clip(Route.Point a, Route.Point b, double bx, double by, double bz, double[] range) {
        range[0] = 0;
        range[1] = 1;
        return axis(a.x() - bx, b.x() - a.x(), range) && axis(a.y() - by, b.y() - a.y(), range)
                && axis(a.z() - bz, b.z() - a.z(), range) && range[1] > range[0];
    }

    private static boolean axis(double from, double d, double[] range) {
        if (Math.abs(d) < 1e-9) return from >= 0 && from < Cells.SIZE;
        double t0 = -from / d, t1 = (Cells.SIZE - from) / d;
        range[0] = Math.max(range[0], Math.min(t0, t1));
        range[1] = Math.min(range[1], Math.max(t0, t1));
        return range[0] <= range[1];
    }
}
