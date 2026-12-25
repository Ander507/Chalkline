package dev.ander507.chalkline.model;

import java.util.Locale;

/** How the edge of a block or face marker is drawn. */
public enum Outline {
    THIN, THICK, CORNERS, DASHED, FILL, OUTLINE_FILL, POINTS, CHALK;

    public String key() {
        return "chalkline.outline." + name().toLowerCase(Locale.ROOT);
    }

    public boolean filled() {
        return this == FILL || this == OUTLINE_FILL;
    }
}
