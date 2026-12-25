package dev.ander507.chalkline.geom;

import dev.ander507.chalkline.model.Route;
import java.util.function.LongConsumer;

/** The 32-block grid used for spatial lookup, meshing and culling. */
public final class Cells {
    public static final int SHIFT = 5;
    public static final int SIZE = 1 << SHIFT;
    /** Radius of the sphere around a cell, plus the bit that marks may stick out. */
    public static final double RADIUS = SIZE * 0.8661 + 0.6;

    private static final int MASK = (1 << 21) - 1;

    private Cells() { }

    public static int coord(double v) {
        return (int) Math.floor(v) >> SHIFT;
    }

    public static long key(int cx, int cy, int cz) {
        return (long) (cx & MASK) << 42 | (long) (cy & MASK) << 21 | cz & MASK;
    }

    public static int x(long key) {
        return (int) (key << 1 >> 43);
    }

    public static int y(long key) {
        return (int) (key << 22 >> 43);
    }

    public static int z(long key) {
        return (int) (key << 43 >> 43);
    }

    /** Visits every cell a segment passes through, once each and in order (Amanatides-Woo). */
    public static void along(Route.Point a, Route.Point b, LongConsumer visit) {
        int cx = coord(a.x()), cy = coord(a.y()), cz = coord(a.z());
        int ex = coord(b.x()), ey = coord(b.y()), ez = coord(b.z());
        double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double tx = first(a.x(), dx, cx, sx), ty = first(a.y(), dy, cy, sy), tz = first(a.z(), dz, cz, sz);
        double stepX = dx == 0 ? 0 : SIZE / Math.abs(dx), stepY = dy == 0 ? 0 : SIZE / Math.abs(dy), stepZ = dz == 0 ? 0 : SIZE / Math.abs(dz);
        visit.accept(key(cx, cy, cz));
        int steps = Math.abs(ex - cx) + Math.abs(ey - cy) + Math.abs(ez - cz);
        for (int i = 0; i < steps; i++) {
            // Never step past the end cell on an axis, so rounding cannot make the walk miss its target
            boolean canX = cx != ex, canY = cy != ey, canZ = cz != ez;
            if (canX && (!canY || tx <= ty) && (!canZ || tx <= tz)) {
                cx += sx;
                tx += stepX;
            } else if (canY && (!canZ || ty <= tz)) {
                cy += sy;
                ty += stepY;
            } else {
                cz += sz;
                tz += stepZ;
            }
            visit.accept(key(cx, cy, cz));
        }
    }

    private static double first(double from, double d, int cell, int step) {
        if (d == 0) return Double.POSITIVE_INFINITY;
        double edge = (step > 0 ? cell + 1 : cell) * (double) SIZE;
        return (edge - from) / d;
    }
}
