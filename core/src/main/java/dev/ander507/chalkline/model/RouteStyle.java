package dev.ander507.chalkline.model;

import java.util.Locale;

public enum RouteStyle {
    LINE, DASHED, DOTTED,
    /** A line with small arrowheads. */
    ARROWS,
    /** A strip of chevrons lying on the floor. */
    CHEVRONS,
    /** Only the points, no connection. */
    POINTS;

    public String key() {
        return "chalkline.route." + name().toLowerCase(Locale.ROOT);
    }
}
