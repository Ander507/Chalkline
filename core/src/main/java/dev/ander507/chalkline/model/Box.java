package dev.ander507.chalkline.model;

/**
 * The part of the block a marker wraps, in block-local 0..1 coordinates. It is taken from the block the player was
 * looking at when placing the marker and never updated afterwards, so it cannot reveal later changes to the world.
 */
public record Box(float x0, float y0, float z0, float x1, float y1, float z1) {
    public static final Box FULL = new Box(0, 0, 0, 1, 1, 1);

    /** Clamps to a sane, non-empty box. Shapes like fences may reach outside their block. */
    public static Box of(double x0, double y0, double z0, double x1, double y1, double z1) {
        float ax = clamp(x0), ay = clamp(y0), az = clamp(z0), bx = clamp(x1), by = clamp(y1), bz = clamp(z1);
        if (!(bx - ax >= 0.01f && by - ay >= 0.01f && bz - az >= 0.01f)) return FULL;
        Box box = new Box(ax, ay, az, bx, by, bz);
        return box.equals(FULL) ? FULL : box;
    }

    private static float clamp(double v) {
        return Double.isFinite(v) ? (float) Math.max(-0.5, Math.min(1.5, v)) : Float.NaN;
    }

    public Box rotated(int quarterTurns) {
        Box b = this;
        for (int i = 0; i < Math.floorMod(quarterTurns, 4); i++) {
            b = new Box(1 - b.z1, b.y0, b.x0, 1 - b.z0, b.y1, b.x1);
        }
        return b.equals(FULL) ? FULL : b;
    }

    public Box mirrored(boolean mirrorX, boolean mirrorZ) {
        return new Box(mirrorX ? 1 - x1 : x0, y0, mirrorZ ? 1 - z1 : z0, mirrorX ? 1 - x0 : x1, y1, mirrorZ ? 1 - z0 : z1);
    }
}
