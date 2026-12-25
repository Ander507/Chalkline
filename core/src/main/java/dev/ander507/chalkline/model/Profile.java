package dev.ander507.chalkline.model;

import java.util.UUID;

public record Profile(UUID id, String name, String description, String notes, Symbol icon, int color, long created,
                      long modified, boolean visible, boolean locked, int order) implements Entity {
    public Profile {
        name = Text.line(name, Text.NAME);
        description = Text.line(description, Text.LINE);
        notes = Text.body(notes, Text.BODY);
        if (icon == null) icon = Symbol.NONE;
    }

    public static Profile create(String name, int color, long now, int order) {
        return new Profile(UUID.randomUUID(), name, "", "", Symbol.FLAG, color, now, now, true, false, order);
    }

    public Profile withText(String name, String description, String notes) {
        return new Profile(id, name, description, notes, icon, color, created, modified, visible, locked, order);
    }

    public Profile withLook(Symbol icon, int color) {
        return new Profile(id, name, description, notes, icon, color, created, modified, visible, locked, order);
    }

    public Profile withVisible(boolean v) {
        return new Profile(id, name, description, notes, icon, color, created, modified, v, locked, order);
    }

    public Profile withLocked(boolean v) {
        return new Profile(id, name, description, notes, icon, color, created, modified, visible, v, order);
    }

    public Profile withModified(long v) {
        return new Profile(id, name, description, notes, icon, color, created, v, visible, locked, order);
    }

    public Profile withIdentity(UUID id, String name, int order) {
        return new Profile(id, name, description, notes, icon, color, created, modified, visible, locked, order);
    }
}
