package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.geom.Colors;
import dev.ander507.chalkline.geom.Glyphs;
import java.util.ArrayList;
import java.util.List;

/** Drawing helpers and the one set of colours and sizes every screen uses. */
public final class Ui {
    public static final int BACK = 0xF2101113;
    public static final int PANEL = 0xFF18181B;
    public static final int RAISED = 0xFF232327;
    public static final int HOVER = 0xFF2E2E33;
    public static final int LINE = 0xFF33333A;
    public static final int WELL = 0xFF0C0D0F;
    public static final int TEXT = 0xFFF8FAFC;
    public static final int SOFT = 0xFFD4D4D8;
    public static final int MUTED = 0xFFA1A1AA;
    public static final int FAINT = 0xFF71717A;
    public static final int CYAN = 0xFF22D3EE;
    public static final int CYAN_DARK = 0xFF155E6B;
    public static final int RED = 0xFFF87171;
    public static final int GREEN = 0xFF4ADE80;

    public static final int ROW = 16;
    public static final int GAP = 4;

    public final Canvas c;
    public int mouseX, mouseY;
    /** Turns muted text lighter and borders stronger. */
    public final boolean highContrast;

    public Ui(Canvas c, boolean highContrast) {
        this.c = c;
        this.highContrast = highContrast;
    }

    public int muted() {
        return highContrast ? SOFT : MUTED;
    }

    public void frame(int x, int y, int w, int h, int fill, int border) {
        c.fill(x, y, x + w, y + h, highContrast && border == LINE ? MUTED : border);
        c.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    public void border(int x, int y, int w, int h, int color) {
        c.fill(x, y, x + w, y + 1, color);
        c.fill(x, y + h - 1, x + w, y + h, color);
        c.fill(x, y + 1, x + 1, y + h - 1, color);
        c.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    public void text(String s, int x, int y, int color) {
        c.text(s, x, y, color, false);
    }

    /** Cuts text that does not fit and ends it with "...". */
    public void text(String s, int x, int y, int maxWidth, int color) {
        c.text(fit(c, s, maxWidth), x, y, color, false);
    }

    public void centered(String s, int cx, int y, int maxWidth, int color) {
        String f = fit(c, s, maxWidth);
        c.text(f, cx - c.textWidth(f) / 2, y, color, false);
    }

    public static String fit(Canvas c, String s, int max) {
        if (c.textWidth(s) <= max) return s;
        int dots = c.textWidth("...");
        if (dots > max) return "";
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (c.textWidth(s.substring(0, mid)) + dots <= max) lo = mid;
            else hi = mid - 1;
        }
        if (lo > 0 && Character.isHighSurrogate(s.charAt(lo - 1))) lo--;
        return s.substring(0, lo).stripTrailing() + "...";
    }

    public static List<String> wrap(Canvas c, String s, int width) {
        List<String> out = new ArrayList<>();
        for (String paragraph : s.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ", -1)) {
                String next = line.isEmpty() ? word : line + " " + word;
                if (c.textWidth(next) <= width || line.isEmpty()) {
                    line = new StringBuilder(next);
                } else {
                    out.add(line.toString());
                    line = new StringBuilder(word);
                }
                while (c.textWidth(line.toString()) > width && line.length() > 1) { // A single word wider than the line
                    int n = line.length() - 1;
                    while (n > 1 && c.textWidth(line.substring(0, n)) > width) n--;
                    out.add(line.substring(0, n));
                    line.delete(0, n);
                }
            }
            out.add(line.toString());
        }
        return out;
    }

    /** Wrapped text; returns the y below the last line. */
    public int paragraph(String s, int x, int y, int width, int color) {
        for (String l : wrap(c, s, width)) {
            text(l, x, y, color);
            y += 10;
        }
        return y;
    }

    public void icon(String name, int x, int y, int color) {
        glyph(Glyphs.get(name), x, y, 1, color);
    }

    public void glyph(Glyphs.Glyph g, int x, int y, int scale, int color) {
        for (Glyphs.Rect r : g.fill()) c.fill(x + r.x0() * scale, y + r.y0() * scale, x + r.x1() * scale, y + r.y1() * scale, color);
    }

    /** A colour sample. Transparent colours show a checkerboard. */
    public void swatch(int x, int y, int w, int h, int argb) {
        c.fill(x, y, x + w, y + h, 0xFF52525B);
        checker(x + 1, y + 1, w - 2, h - 2, argb);
    }

    public void checker(int x, int y, int w, int h, int argb) {
        if (Colors.alpha(argb) < 255) {
            c.fill(x, y, x + w, y + h, 0xFF9CA3AF);
            for (int j = 0; j * 4 < h; j++) {
                for (int i = j & 1; i * 4 < w; i += 2) c.fill(x + i * 4, y + j * 4, Math.min(x + w, x + i * 4 + 4), Math.min(y + h, y + j * 4 + 4), 0xFF6B7280);
            }
        }
        c.fill(x, y, x + w, y + h, argb);
    }

    public void focusRing(int x, int y, int w, int h) {
        border(x - 1, y - 1, w + 2, h + 2, CYAN);
    }
}
