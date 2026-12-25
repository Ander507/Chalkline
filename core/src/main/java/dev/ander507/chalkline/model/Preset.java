package dev.ander507.chalkline.model;

import java.util.UUID;

/**
 * A complete marking tool: what to place and how it looks. Lives in the global config, not in a workspace.
 *
 * @param name          shown to the user; built-in presets use a translation key starting with '@'
 * @param expirySeconds see {@link Expiry#in}
 */
public record Preset(UUID id, String name, MarkerType type, Style style, String label, int expirySeconds) {
    public Preset {
        name = Text.line(name, Text.NAME);
        label = Text.line(label, Text.LABEL);
        if (type == null) type = MarkerType.BLOCK;
        expirySeconds = Math.max(Expiry.SECONDS_DISCONNECT, Math.min(Expiry.MAX_SECONDS, expirySeconds));
    }

    public Preset withName(String v) {
        return new Preset(id, v, type, style, label, expirySeconds);
    }

    public Preset withType(MarkerType v) {
        return new Preset(id, name, v, style, label, expirySeconds);
    }

    public Preset withStyle(Style v) {
        return new Preset(id, name, type, v, label, expirySeconds);
    }

    public Preset withLabel(String v) {
        return new Preset(id, name, type, style, v, expirySeconds);
    }

    public Preset withExpiry(int v) {
        return new Preset(id, name, type, style, label, v);
    }

    public Preset withId(UUID v) {
        return new Preset(v, name, type, style, label, expirySeconds);
    }
}
