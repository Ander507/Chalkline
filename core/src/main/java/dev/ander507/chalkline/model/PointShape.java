package dev.ander507.chalkline.model;

import java.util.Locale;

public enum PointShape {
    DOT, RING, CROSS, PLUS, DIAMOND;

    public String key() {
        return "chalkline.point." + name().toLowerCase(Locale.ROOT);
    }
}
