package dev.ander507.chalkline.geom;

import dev.ander507.chalkline.model.Route;

/** Draws the part of a route that lies inside one cell. */
public final class RouteMesher {
    /** Longer segments are not drawn. Hand-placed points are never this far apart; broken imports might be. */
    public static final double MAX_SEGMENT = 512;

    private static final double DASH = 0.35;
    private static final double DASH_STEP = 0.6;
    private static final double ARROW_STEP = 2.5;

    private final Mesh.Builder out;
    private final double[] range = new double[2];

    // Orthonormal frame of the current segment
    private double dx, dy, dz, ux, uy, uz, vx, vy, vz;
    private double ax, ay, az;

    public RouteMesher(Mesh.Builder out) {
        this.out = out;
    }

    public static boolean drawable(Route.Point a, Route.Point b) {
        double x = b.x() - a.x(), y = b.y() - a.y(), z = b.z() - a.z();
        double sq = x * x + y * y + z * z;
        return sq > 1e-6 && sq <= MAX_SEGMENT * MAX_SEGMENT;
    }

    public void add(Route r, int cx, int cy, int cz, Lod lod, float widthScale) {
        double half = r.thickness() / 32.0 * lod.width * widthScale;
        double bx = (double) cx * Cells.SIZE, by = (double) cy * Cells.SIZE, bz = (double) cz * Cells.SIZE;
        for (int i = 0; i < r.points().size(); i++) {
            Route.Point p = r.points().get(i);
            if (Cells.coord(p.x()) == cx && Cells.coord(p.y()) == cy && Cells.coord(p.z()) == cz) {
                node(p.x() - bx, p.y() - by, p.z() - bz, half * 1.7, r.color());
            }
        }
        for (int s = 0; s < r.segments(); s++) {
            Route.Point a = r.points().get(s), b = r.segmentEnd(s);
            if (!drawable(a, b) || !clip(a, b, bx, by, bz, range)) continue;
            double len = frame(a, b);
            ax = a.x() - bx;
            ay = a.y() - by;
            az = a.z() - bz;
            double from = range[0] * len, to = range[1] * len;
            if (r.dotted()) {
                for (double t = Math.floor(from / DASH_STEP) * DASH_STEP; t < to; t += DASH_STEP) {
                    double t0 = Math.max(from, t), t1 = Math.min(to, t + DASH);
                    if (t1 > t0) prism(t0, t1, half, r.color());
                }
            } else {
                prism(from, to, half, r.color());
            }
            if (r.arrows()) {
                int n = Math.max(1, (int) (len / ARROW_STEP));
                for (int i = 0; i < n; i++) {
                    double t = len * (i + 0.5) / n;
                    if (t >= from && t < to) arrow(t, Math.max(half * 3, 0.1), r.color());
                }
            }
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

    private double frame(Route.Point a, Route.Point b) {
        dx = b.x() - a.x();
        dy = b.y() - a.y();
        dz = b.z() - a.z();
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= len;
        dy /= len;
        dz /= len;
        // u: horizontal and perpendicular to the segment. Vertical segments use the x axis.
        double h = Math.sqrt(dx * dx + dz * dz);
        if (h < 1e-4) {
            ux = 1;
            uz = 0;
        } else {
            ux = -dz / h;
            uz = dx / h;
        }
        uy = 0;
        vx = uy * dz - uz * dy;
        vy = uz * dx - ux * dz;
        vz = ux * dy - uy * dx;
        return len;
    }

    private void quad(double t0, double u0, double v0, double t1, double u1, double v1, double t2, double u2, double v2, double t3, double u3, double v3, int c) {
        out.quad(px(t0, u0, v0), py(t0, u0, v0), pz(t0, u0, v0), px(t1, u1, v1), py(t1, u1, v1), pz(t1, u1, v1),
                px(t2, u2, v2), py(t2, u2, v2), pz(t2, u2, v2), px(t3, u3, v3), py(t3, u3, v3), pz(t3, u3, v3), c);
    }

    private double px(double t, double u, double v) {
        return ax + dx * t + ux * u + vx * v;
    }

    private double py(double t, double u, double v) {
        return ay + dy * t + uy * u + vy * v;
    }

    private double pz(double t, double u, double v) {
        return az + dz * t + uz * u + vz * v;
    }

    private void prism(double t0, double t1, double h, int c) {
        int side = Colors.mix(c, 0xFF000000 & c, 0.25f); // Slightly darker sides give the line some body
        quad(t0, -h, h, t1, -h, h, t1, h, h, t0, h, h, c);
        quad(t0, -h, -h, t1, -h, -h, t1, h, -h, t0, h, -h, c);
        quad(t0, h, -h, t1, h, -h, t1, h, h, t0, h, h, side);
        quad(t0, -h, -h, t1, -h, -h, t1, -h, h, t0, -h, h, side);
    }

    private void arrow(double t, double r, int c) {
        double back = t - r, tip = t + r * 1.6;
        int side = Colors.mix(c, 0xFF000000 & c, 0.25f);
        quad(back, -r, r, back, r, r, tip, 0, 0, tip, 0, 0, c);
        quad(back, -r, -r, back, r, -r, tip, 0, 0, tip, 0, 0, c);
        quad(back, r, -r, back, r, r, tip, 0, 0, tip, 0, 0, side);
        quad(back, -r, -r, back, -r, r, tip, 0, 0, tip, 0, 0, side);
        quad(back, -r, -r, back, r, -r, back, r, r, back, -r, r, side);
    }

    private void node(double x, double y, double z, double h, int c) {
        int side = Colors.mix(c, 0xFF000000 & c, 0.25f);
        double x0 = x - h, x1 = x + h, y0 = y - h, y1 = y + h, z0 = z - h, z1 = z + h;
        out.quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, c);
        out.quad(x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, side);
        out.quad(x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, side);
        out.quad(x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, side);
        out.quad(x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, side);
        out.quad(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, side);
    }
}
