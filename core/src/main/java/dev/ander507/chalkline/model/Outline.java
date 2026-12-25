package dev.ander507.chalkline.model;

import java.util.Locale;

/** How a block or face marker is drawn. Neighbours with the same look always share one contour. */
public enum Outline {
    /** One thin line, nothing else. */
    PRECISION,
    /** Only the corners. */
    BRACKETS,
    /** A light tint with a hairline around it. */
    SURFACE,
    /** Grainy strokes fixed to the blocks. */
    CHALK,
    DASHED,
    /** A stronger line that joins even when joining is switched off. */
    CONTOUR,
    /** Nothing but the symbol, or a dot. */
    MINIMAL,
    /** Corners and a faint tint. */
    HYBRID;

    public String key() {
        return "chalkline.outline." + name().toLowerCase(Locale.ROOT);
    }

    public boolean filled() {
        return this == SURFACE || this == HYBRID;
    }

    /** Names from before the styles were redrawn, still found in saved worlds and shared files. Null when unknown. */
    public static Outline parse(String name) {
        return switch (name) {
            case "THIN" -> PRECISION;
            case "THICK" -> CONTOUR;
            case "CORNERS", "POINTS" -> BRACKETS;
            case "FILL", "OUTLINE_FILL" -> SURFACE;
            default -> {
                for (Outline o : values()) if (o.name().equals(name)) yield o;
                yield null;
            }
        };
    }
}
