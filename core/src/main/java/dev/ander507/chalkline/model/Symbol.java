package dev.ander507.chalkline.model;

import java.util.Locale;

/** The marker icon set. NONE means "no symbol". The pixel art lives in {@code geom.Glyphs}. */
public enum Symbol {
    NONE, CROSS, CHECK, WARNING, ARROW, CIRCLE, DIAMOND, SKULL, FLAG, EXCLAMATION, QUESTION, DROPLET, BOLT, LEVER,
    PEARL, PICKAXE, SHIELD, FOOTSTEP, TARGET, DOOR, DANGER, SAFE, BREAK, EXIT,
    HOME, BASE, TRAP, PORTAL, CHEST, REDSTONE, TNT, FARM, VILLAGE, STAR, PIN;

    /** The icons offered first for waypoints. */
    public static final java.util.List<Symbol> PLACES = java.util.List.of(HOME, BASE, TRAP, DANGER, SKULL, FLAG, SAFE, EXIT, PORTAL, CHEST,
            PEARL, DROPLET, REDSTONE, TNT, FARM, VILLAGE, STAR, DIAMOND, QUESTION, PIN);

    public String key() {
        return "chalkline.symbol." + name().toLowerCase(Locale.ROOT);
    }
}
