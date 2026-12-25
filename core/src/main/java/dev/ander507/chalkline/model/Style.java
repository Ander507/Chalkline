package dev.ander507.chalkline.model;

/** Everything about how a marker looks. Colours are ARGB. */
public record Style(Outline outline, int lineColor, int fillColor, int textColor, int symbolColor, Symbol symbol,
                    PointShape point, float pointSize, float labelScale, boolean labelBackground, boolean labelShadow, SymbolLook look) {
    public static final float MIN_POINT_SIZE = 0.05f;
    public static final float MAX_POINT_SIZE = 0.5f;
    public static final float MIN_LABEL_SCALE = 0.5f;
    public static final float MAX_LABEL_SCALE = 3f;

    public Style {
        if (outline == null) outline = Outline.HYBRID;
        if (symbol == null) symbol = Symbol.NONE;
        if (point == null) point = PointShape.DOT;
        if (look == null) look = SymbolLook.DEFAULT;
        pointSize = clamp(pointSize, MIN_POINT_SIZE, MAX_POINT_SIZE, 0.2f);
        labelScale = clamp(labelScale, MIN_LABEL_SCALE, MAX_LABEL_SCALE, 1f);
    }

    private static float clamp(float v, float min, float max, float fallback) {
        return Float.isFinite(v) ? Math.max(min, Math.min(max, v)) : fallback;
    }

    public static Style of(Outline outline, Symbol symbol, int rgb) {
        int opaque = 0xFF000000 | rgb;
        return new Style(outline, opaque, (outline == Outline.SURFACE ? 0x1C000000 : 0x14000000) | (rgb & 0xFFFFFF), 0xFFF8FAFC, opaque, symbol, PointShape.DOT,
                0.2f, 1f, true, false, SymbolLook.DEFAULT);
    }

    /** Recolours line, fill and symbol together, keeping each one's own opacity. */
    public Style withColor(int argb) {
        return new Style(outline, argb, (fillColor & 0xFF000000) | (argb & 0xFFFFFF), textColor,
                (symbolColor & 0xFF000000) | (argb & 0xFFFFFF), symbol, point, pointSize, labelScale, labelBackground, labelShadow, look);
    }

    public Style withOutline(Outline v) {
        return new Style(v, lineColor, fillColor, textColor, symbolColor, symbol, point, pointSize, labelScale, labelBackground, labelShadow, look);
    }

    public Style withLineColor(int v) {
        return new Style(outline, v, fillColor, textColor, symbolColor, symbol, point, pointSize, labelScale, labelBackground, labelShadow, look);
    }

    public Style withFillColor(int v) {
        return new Style(outline, lineColor, v, textColor, symbolColor, symbol, point, pointSize, labelScale, labelBackground, labelShadow, look);
    }

    public Style withTextColor(int v) {
        return new Style(outline, lineColor, fillColor, v, symbolColor, symbol, point, pointSize, labelScale, labelBackground, labelShadow, look);
    }

    public Style withSymbolColor(int v) {
        return new Style(outline, lineColor, fillColor, textColor, v, symbol, point, pointSize, labelScale, labelBackground, labelShadow, look);
    }

    public Style withSymbol(Symbol v) {
        return new Style(outline, lineColor, fillColor, textColor, symbolColor, v, point, pointSize, labelScale, labelBackground, labelShadow, look);
    }

    public Style withPoint(PointShape v) {
        return new Style(outline, lineColor, fillColor, textColor, symbolColor, symbol, v, pointSize, labelScale, labelBackground, labelShadow, look);
    }

    public Style withPointSize(float v) {
        return new Style(outline, lineColor, fillColor, textColor, symbolColor, symbol, point, v, labelScale, labelBackground, labelShadow, look);
    }

    public Style withLabel(float scale, boolean background, boolean shadow) {
        return new Style(outline, lineColor, fillColor, textColor, symbolColor, symbol, point, pointSize, scale, background, shadow, look);
    }

    public Style withLook(SymbolLook v) {
        return new Style(outline, lineColor, fillColor, textColor, symbolColor, symbol, point, pointSize, labelScale, labelBackground, labelShadow, v);
    }
}
