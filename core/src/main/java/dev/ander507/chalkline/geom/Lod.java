package dev.ander507.chalkline.geom;

/**
 * Detail levels by distance. Farther levels float slightly higher above the surface, because depth precision drops
 * with distance and marks would flicker otherwise, and draw thicker lines so they do not thin out below a pixel.
 */
public enum Lod {
    NEAR(0, 0.003, 1f, true), MID(20, 0.010, 1.25f, true), FAR(52, 0.035, 2f, false), DISTANT(104, 0.09, 3.5f, false);

    private static final Lod[] ALL = values();
    private static final double HYSTERESIS = 4;

    final double from;
    final double lift;
    final float width;
    final boolean detail;

    Lod(double from, double lift, float width, boolean detail) {
        this.from = from;
        this.lift = lift;
        this.width = width;
        this.detail = detail;
    }

    /** Picks the level for a distance, keeping the current one near a boundary so cells do not rebuild back and forth. */
    public static Lod pick(double distance, Lod current) {
        Lod best = NEAR;
        for (Lod l : ALL) if (distance >= l.from) best = l;
        if (current != null && best != current) {
            double edge = best.ordinal() > current.ordinal() ? ALL[current.ordinal() + 1].from : current.from;
            if (Math.abs(best.ordinal() - current.ordinal()) == 1 && Math.abs(distance - edge) < HYSTERESIS) return current;
        }
        return best;
    }
}
