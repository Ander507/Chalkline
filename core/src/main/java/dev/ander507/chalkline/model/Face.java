package dev.ander507.chalkline.model;

/** A block side. Order matches Minecraft's Direction so adapters can convert by ordinal. */
public enum Face {
    DOWN(0, -1, 0), UP(0, 1, 0), NORTH(0, 0, -1), SOUTH(0, 0, 1), WEST(-1, 0, 0), EAST(1, 0, 0);

    public static final Face[] ALL = values();

    public final int dx;
    public final int dy;
    public final int dz;

    Face(int dx, int dy, int dz) {
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
    }

    /** This side after turning the world clockwise (seen from above) in steps of 90 degrees. */
    public Face rotated(int quarterTurns) {
        Face f = this;
        for (int i = 0; i < Math.floorMod(quarterTurns, 4); i++) {
            f = switch (f) {
                case NORTH -> EAST;
                case EAST -> SOUTH;
                case SOUTH -> WEST;
                case WEST -> NORTH;
                default -> f;
            };
        }
        return f;
    }

    public Face mirrored(boolean mirrorX, boolean mirrorZ) {
        if (mirrorX && dx != 0) return this == WEST ? EAST : WEST;
        if (mirrorZ && dz != 0) return this == NORTH ? SOUTH : NORTH;
        return this;
    }
}
