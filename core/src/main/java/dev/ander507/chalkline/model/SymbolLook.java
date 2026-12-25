package dev.ander507.chalkline.model;

import java.util.Locale;

/** Where a marker's symbol or number sits. Faces never change with the camera. */
public record SymbolLook(Place place, int faces, boolean corner, Badge badge) {
    public enum Place {
        /** The side that was clicked. */
        CLICKED,
        TOP,
        /** The sides picked in {@link SymbolLook#faces}. */
        CHOSEN,
        ALL;

        public String key() {
            return "chalkline.place." + name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Badge {
        PLAIN, OUTLINED, FILLED;

        public String key() {
            return "chalkline.badge." + name().toLowerCase(Locale.ROOT);
        }
    }

    public static final SymbolLook DEFAULT = new SymbolLook(Place.CLICKED, 0, false, Badge.PLAIN);

    /** @param faces one bit per {@link Face}, by ordinal; only used by {@link Place#CHOSEN} */
    public SymbolLook {
        if (place == null) place = Place.CLICKED;
        if (badge == null) badge = Badge.PLAIN;
        faces &= 63;
    }

    public boolean on(Face f, Face clicked) {
        return switch (place) {
            case CLICKED -> f == clicked;
            case TOP -> f == Face.UP;
            case CHOSEN -> (faces >> f.ordinal() & 1) != 0;
            case ALL -> true;
        };
    }

    public SymbolLook withPlace(Place v) {
        return new SymbolLook(v, faces, corner, badge);
    }

    public SymbolLook withFace(Face f, boolean on) {
        return new SymbolLook(place, on ? faces | 1 << f.ordinal() : faces & ~(1 << f.ordinal()), corner, badge);
    }

    public SymbolLook withCorner(boolean v) {
        return new SymbolLook(place, faces, v, badge);
    }

    public SymbolLook withBadge(Badge v) {
        return new SymbolLook(place, faces, corner, v);
    }
}
