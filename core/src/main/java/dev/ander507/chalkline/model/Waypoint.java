package dev.ander507.chalkline.model;

import java.util.UUID;

/**
 * A place the player saved by hand. Independent of block markings; belongs to a profile only when the player wants it to.
 *
 * @param profileId null when it does not belong to a profile
 * @param folder    free text, empty for none
 * @param range     blocks up to which its label is drawn, 0 for the general setting
 * @param detail    what the label shows
 */
public record Waypoint(UUID id, UUID profileId, String folder, Category category, String name, String description,
                       String dimension, int x, int y, int z, int color, Symbol icon, boolean visible, Detail detail, int range,
                       Expiry expiry, long created) implements Entity {
    public static final int MAX_RANGE = 100_000;
    public static final String OVERWORLD = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";

    public enum Category {
        PLACE, BASE, TRAP, FARM, PORTAL, RESOURCE, DANGER, OTHER;

        public String key() {
            return "chalkline.waypoint.category." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public enum Detail {
        DEFAULT, COMPACT, STANDARD, DETAILED;

        public String key() {
            return "chalkline.waypoint.detail." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public Waypoint {
        name = Text.line(name, Text.NAME);
        folder = Text.line(folder, Text.NAME);
        description = Text.line(description, Text.LINE);
        color |= 0xFF000000;
        range = Math.max(0, Math.min(MAX_RANGE, range));
    }

    /** The matching position on the other side of a Nether portal, or null outside the Overworld and the Nether. */
    public Waypoint throughPortal(UUID id, String name, long now) {
        boolean down = dimension.equals(OVERWORLD);
        if (!down && !dimension.equals(NETHER)) return null;
        long nx = down ? Math.floorDiv(x, 8) : x * 8L, nz = down ? Math.floorDiv(z, 8) : z * 8L;
        if (!Marker.validPosition(nx, y, nz)) return null;
        return new Waypoint(id, profileId, folder, category, name, description, down ? NETHER : OVERWORLD, (int) nx, y, (int) nz,
                color, icon, visible, detail, range, expiry, now);
    }

    public Waypoint copy(UUID id, String name, long now) {
        return new Waypoint(id, profileId, folder, category, name, description, dimension, x, y, z, color, icon, visible, detail, range, expiry, now);
    }

    public Waypoint withProfile(UUID v) {
        return new Waypoint(id, v, folder, category, name, description, dimension, x, y, z, color, icon, visible, detail, range, expiry, created);
    }

    public Waypoint withFolder(String v) {
        return new Waypoint(id, profileId, v, category, name, description, dimension, x, y, z, color, icon, visible, detail, range, expiry, created);
    }

    public Waypoint withCategory(Category v) {
        return new Waypoint(id, profileId, folder, v, name, description, dimension, x, y, z, color, icon, visible, detail, range, expiry, created);
    }

    public Waypoint withText(String name, String description) {
        return new Waypoint(id, profileId, folder, category, name, description, dimension, x, y, z, color, icon, visible, detail, range, expiry, created);
    }

    public Waypoint withPosition(String dimension, int x, int y, int z) {
        return new Waypoint(id, profileId, folder, category, name, description, dimension, x, y, z, color, icon, visible, detail, range, expiry, created);
    }

    public Waypoint withLook(int color, Symbol icon) {
        return new Waypoint(id, profileId, folder, category, name, description, dimension, x, y, z, color, icon, visible, detail, range, expiry, created);
    }

    public Waypoint withVisible(boolean v) {
        return new Waypoint(id, profileId, folder, category, name, description, dimension, x, y, z, color, icon, v, detail, range, expiry, created);
    }

    public Waypoint withDetail(Detail v) {
        return new Waypoint(id, profileId, folder, category, name, description, dimension, x, y, z, color, icon, visible, v, range, expiry, created);
    }

    public Waypoint withRange(int v) {
        return new Waypoint(id, profileId, folder, category, name, description, dimension, x, y, z, color, icon, visible, detail, v, expiry, created);
    }

    public Waypoint withExpiry(Expiry v) {
        return new Waypoint(id, profileId, folder, category, name, description, dimension, x, y, z, color, icon, visible, detail, range, v, created);
    }
}
