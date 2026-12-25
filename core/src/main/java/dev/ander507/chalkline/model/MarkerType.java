package dev.ander507.chalkline.model;

import java.util.Locale;

public enum MarkerType {
    BLOCK, FACE, POINT, SYMBOL, NUMBER;

    public String key() {
        return "chalkline.type." + name().toLowerCase(Locale.ROOT);
    }
}
