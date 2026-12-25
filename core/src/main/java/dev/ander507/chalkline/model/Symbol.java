package dev.ander507.chalkline.model;

import java.util.Locale;

/** The marker icon set. NONE means "no symbol". The pixel art lives in {@code geom.Glyphs}. */
public enum Symbol {
    NONE, CROSS, CHECK, WARNING, ARROW, CIRCLE, DIAMOND, SKULL, FLAG, EXCLAMATION, QUESTION, DROPLET, BOLT, LEVER,
    PEARL, PICKAXE, SHIELD, FOOTSTEP, TARGET, DOOR, DANGER, SAFE, BREAK, EXIT;

    public String key() {
        return "chalkline.symbol." + name().toLowerCase(Locale.ROOT);
    }
}
