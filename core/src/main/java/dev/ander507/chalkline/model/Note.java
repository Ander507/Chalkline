package dev.ander507.chalkline.model;

import java.util.UUID;

/** @param dimension null when the note has no coordinates */
public record Note(UUID id, String title, String body, String dimension, int x, int y, int z, long created, long modified) implements Entity {
    public Note {
        title = Text.line(title, Text.NAME);
        body = Text.body(body, Text.BODY);
    }

    public Note withText(String title, String body, long now) {
        return new Note(id, title, body, dimension, x, y, z, created, now);
    }

    public Note withPosition(String dimension, int x, int y, int z, long now) {
        return new Note(id, title, body, dimension, x, y, z, created, now);
    }
}
