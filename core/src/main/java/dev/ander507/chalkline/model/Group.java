package dev.ander507.chalkline.model;

import java.util.UUID;

/** A named set of markers and routes inside one profile. */
public record Group(UUID id, UUID profileId, String name, int color, boolean visible, boolean locked, int order) implements Entity {
    public Group {
        name = Text.line(name, Text.NAME);
    }

    public static Group create(UUID profileId, String name, int color, int order) {
        return new Group(UUID.randomUUID(), profileId, name, color, true, false, order);
    }

    public Group withName(String v) {
        return new Group(id, profileId, v, color, visible, locked, order);
    }

    public Group withColor(int v) {
        return new Group(id, profileId, name, v, visible, locked, order);
    }

    public Group withVisible(boolean v) {
        return new Group(id, profileId, name, color, v, locked, order);
    }

    public Group withLocked(boolean v) {
        return new Group(id, profileId, name, color, visible, v, order);
    }

    public Group withOrder(int v) {
        return new Group(id, profileId, name, color, visible, locked, v);
    }

    public Group withParent(UUID id, UUID profileId) {
        return new Group(id, profileId, name, color, visible, locked, order);
    }
}
