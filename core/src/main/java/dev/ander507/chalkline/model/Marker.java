package dev.ander507.chalkline.model;

import java.util.UUID;

/**
 * One annotation at a block position.
 *
 * @param groupId  group inside the profile, or null for "no group"
 * @param face     the side the player was looking at; block markers use it only to place their label
 * @param px       hit position inside the block (0..1), used by point markers
 * @param rotation quarter turns for symbols drawn on top or bottom faces, so they face the player who placed them
 * @param number   shown by NUMBER markers
 */
public record Marker(UUID id, UUID profileId, UUID groupId, MarkerType type, String dimension, int x, int y, int z,
                     Face face, float px, float py, float pz, Box box, int rotation, Style style, String label,
                     String description, int number, boolean visible, boolean locked, long created, Expiry expiry) implements Entity {
    public static final int MAX_XZ = 30_000_000;
    public static final int MAX_Y = 2047;
    public static final int MAX_NUMBER = 999;

    public Marker {
        label = Text.line(label, Text.LABEL);
        description = Text.line(description, Text.LINE);
        if (face == null) face = Face.UP;
        if (box == null) box = Box.FULL;
        if (expiry == null) expiry = Expiry.NEVER;
        rotation &= 3;
        number = Math.max(0, Math.min(MAX_NUMBER, number));
        px = unit(px);
        py = unit(py);
        pz = unit(pz);
    }

    private static float unit(float v) {
        return Float.isFinite(v) ? Math.max(-0.5f, Math.min(1.5f, v)) : 0.5f;
    }

    public static boolean validPosition(long x, long y, long z) {
        return Math.abs(x) <= MAX_XZ && Math.abs(z) <= MAX_XZ && Math.abs(y) <= MAX_Y;
    }

    public Marker withStyle(Style v) {
        return new Marker(id, profileId, groupId, type, dimension, x, y, z, face, px, py, pz, box, rotation, v, label, description, number, visible, locked, created, expiry);
    }

    public Marker withType(MarkerType v) {
        return new Marker(id, profileId, groupId, v, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, number, visible, locked, created, expiry);
    }

    public Marker withText(String label, String description) {
        return new Marker(id, profileId, groupId, type, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, number, visible, locked, created, expiry);
    }

    public Marker withNumber(int v) {
        return new Marker(id, profileId, groupId, type, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, v, visible, locked, created, expiry);
    }

    public Marker withGroup(UUID v) {
        return new Marker(id, profileId, v, type, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, number, visible, locked, created, expiry);
    }

    public Marker withVisible(boolean v) {
        return new Marker(id, profileId, groupId, type, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, number, v, locked, created, expiry);
    }

    public Marker withLocked(boolean v) {
        return new Marker(id, profileId, groupId, type, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, number, visible, v, created, expiry);
    }

    public Marker withExpiry(Expiry v) {
        return new Marker(id, profileId, groupId, type, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, number, visible, locked, created, v);
    }

    public Marker withParent(UUID id, UUID profileId, UUID groupId) {
        return new Marker(id, profileId, groupId, type, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, number, visible, locked, created, expiry);
    }

    public Marker moved(String dimension, int x, int y, int z, Face face, float px, float pz, Box box, int rotation) {
        return new Marker(id, profileId, groupId, type, dimension, x, y, z, face, px, py, pz, box, rotation, style, label, description, number, visible, locked, created, expiry);
    }
}
