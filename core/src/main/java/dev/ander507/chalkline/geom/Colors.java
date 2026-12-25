package dev.ander507.chalkline.geom;

import java.util.Locale;

/** ARGB helpers. */
public final class Colors {
    private Colors() { }

    public static int alpha(int argb) {
        return argb >>> 24;
    }

    public static int withAlpha(int argb, int alpha) {
        return (argb & 0xFFFFFF) | Math.max(0, Math.min(255, alpha)) << 24;
    }

    public static int scaleAlpha(int argb, float factor) {
        return withAlpha(argb, Math.round(alpha(argb) * factor));
    }

    public static float luminance(int argb) {
        return (0.299f * (argb >> 16 & 255) + 0.587f * (argb >> 8 & 255) + 0.114f * (argb & 255)) / 255f;
    }

    /** Near-black next to light colours and near-white next to dark ones, so marks stay readable on any block. */
    public static int contrast(int argb) {
        return withAlpha(luminance(argb) > 0.35f ? 0x101113 : 0xE4E4E7, alpha(argb));
    }

    public static int mix(int a, int b, float t) {
        int r = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int ca = a >>> shift & 255, cb = b >>> shift & 255;
            r |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return r;
    }

    /** @param h 0..1, @param s 0..1, @param v 0..1; result is opaque */
    public static int hsv(float h, float s, float v) {
        float hh = (h - (float) Math.floor(h)) * 6;
        int i = (int) hh;
        float f = hh - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        return switch (i % 6) {
            case 0 -> rgb(v, t, p);
            case 1 -> rgb(q, v, p);
            case 2 -> rgb(p, v, t);
            case 3 -> rgb(p, q, v);
            case 4 -> rgb(t, p, v);
            default -> rgb(v, p, q);
        };
    }

    private static int rgb(float r, float g, float b) {
        return 0xFF000000 | Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }

    public static float[] toHsv(int argb) {
        float r = (argb >> 16 & 255) / 255f, g = (argb >> 8 & 255) / 255f, b = (argb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = 0;
        if (d > 0) {
            if (max == r) h = ((g - b) / d + 6) % 6;
            else if (max == g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
        }
        return new float[]{h / 6, max == 0 ? 0 : d / max, max};
    }

    /** #RRGGBB, or #AARRGGBB when not opaque. */
    public static String toHex(int argb) {
        return alpha(argb) == 255 ? String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF) : String.format(Locale.ROOT, "#%08X", argb);
    }

    /** Accepts RGB, RRGGBB and AARRGGBB with or without '#'. Returns null when it is not a colour. */
    public static Integer parseHex(String s) {
        if (s == null) return null;
        String h = s.trim();
        if (h.startsWith("#")) h = h.substring(1);
        if (!h.matches("[0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8}")) return null;
        if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
        int v = Integer.parseUnsignedInt(h, 16);
        return h.length() == 8 ? v : 0xFF000000 | v;
    }
}
