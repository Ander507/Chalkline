package dev.ander507.chalkline.geom;

import dev.ander507.chalkline.geom.Glyphs.Glyph;
import dev.ander507.chalkline.geom.Glyphs.Rect;
import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.PointShape;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;

/**
 * Turns markers into quads lying just above block faces, as if drawn on them with chalk. Everything is ordinary
 * depth-tested geometry in front of the surface, so whatever hides the surface hides the mark.
 */
public final class MarkerMesher {
    private static final double PX = 1 / 16.0;

    /** How much a marker is toned down or emphasised while a sequence is running. */
    public enum Emphasis { NONE, CURRENT, DONE }

    private final Mesh.Builder out;
    private double thickness = 1;
    private boolean contrast = true;
    private float fillOpacity = 1;

    // Set per marker
    private double ox, oy, oz;
    private Lod lod = Lod.NEAR;
    private float fade = 1;
    private boolean notched;

    public MarkerMesher(Mesh.Builder out) {
        this.out = out;
    }

    public void configure(double thickness, boolean contrast, float fillOpacity) {
        this.thickness = thickness;
        this.contrast = contrast;
        this.fillOpacity = fillOpacity;
    }

    /** @param bx world position of the mesh origin; vertices are stored relative to it to stay precise far from spawn */
    public void add(Marker m, long bx, long by, long bz, Lod lod, Emphasis emphasis) {
        ox = m.x() - bx;
        oy = m.y() - by;
        oz = m.z() - bz;
        this.lod = lod;
        fade = emphasis == Emphasis.DONE ? 0.35f : 1;
        notched = m.expiry().temporary();
        Style s = m.style();
        switch (m.type()) {
            case BLOCK -> {
                for (Face f : Face.ALL) {
                    frame(m, f);
                    symbol(m, f, s.symbol() == Symbol.NONE ? null : Glyphs.get(s.symbol().name()));
                }
            }
            case FACE -> {
                frame(m, m.face());
                symbol(m, m.face(), s.symbol() == Symbol.NONE ? null : Glyphs.get(s.symbol().name()));
            }
            case SYMBOL -> symbol(m, m.face(), Glyphs.get((s.symbol() == Symbol.NONE ? Symbol.CROSS : s.symbol()).name()));
            case NUMBER -> symbol(m, m.face(), Glyphs.number(m.number()));
            case POINT -> point(m);
        }
        if (emphasis == Emphasis.CURRENT) highlight(m);
    }

    private int tint(int argb) {
        return fade == 1 ? argb : Colors.scaleAlpha(argb, fade);
    }

    // ---- Face-local drawing. u runs right and v runs down, as seen when looking straight at the face. ----

    private Box box = Box.FULL;
    private Face face = Face.UP;
    private double plane;

    private void onFace(Box box, Face face, double liftFactor) {
        this.box = box;
        this.face = face;
        double lift = lod.lift * liftFactor;
        plane = switch (face) {
            case DOWN -> box.y0() - lift;
            case UP -> box.y1() + lift;
            case NORTH -> box.z0() - lift;
            case SOUTH -> box.z1() + lift;
            case WEST -> box.x0() - lift;
            case EAST -> box.x1() + lift;
        };
    }

    private double faceWidth() {
        return face.dx != 0 ? box.z1() - box.z0() : box.x1() - box.x0();
    }

    private double faceHeight() {
        return face.dy != 0 ? box.z1() - box.z0() : box.y1() - box.y0();
    }

    /** A rectangle on the current face, in blocks from the face's top left corner. */
    private void rect(double u0, double v0, double u1, double v1, int argb) {
        int c = tint(argb);
        switch (face) {
            case UP, DOWN -> {
                double x0 = box.x0() + u0, x1 = box.x0() + u1;
                double z0 = face == Face.UP ? box.z0() + v0 : box.z1() - v0, z1 = face == Face.UP ? box.z0() + v1 : box.z1() - v1;
                put(x0, plane, z0, x0, plane, z1, x1, plane, z1, x1, plane, z0, c);
            }
            case NORTH, SOUTH -> {
                double x0 = face == Face.SOUTH ? box.x0() + u0 : box.x1() - u0, x1 = face == Face.SOUTH ? box.x0() + u1 : box.x1() - u1;
                double y0 = box.y1() - v0, y1 = box.y1() - v1;
                put(x0, y0, plane, x0, y1, plane, x1, y1, plane, x1, y0, plane, c);
            }
            case WEST, EAST -> {
                double z0 = face == Face.WEST ? box.z0() + u0 : box.z1() - u0, z1 = face == Face.WEST ? box.z0() + u1 : box.z1() - u1;
                double y0 = box.y1() - v0, y1 = box.y1() - v1;
                put(plane, y0, z0, plane, y1, z0, plane, y1, z1, plane, y0, z1, c);
            }
        }
    }

    private void put(double x0, double y0, double z0, double x1, double y1, double z1,
                     double x2, double y2, double z2, double x3, double y3, double z3, int c) {
        out.quad(ox + x0, oy + y0, oz + z0, ox + x1, oy + y1, oz + z1, ox + x2, oy + y2, oz + z2, ox + x3, oy + y3, oz + z3, c);
    }

    private void frame(Marker m, Face f) {
        Style s = m.style();
        onFace(m.box(), f, 0.5);
        double w = faceWidth(), h = faceHeight();
        if (s.outline().filled()) {
            rect(0, 0, w, h, Colors.scaleAlpha(s.fillColor(), fillOpacity));
        }
        if (s.outline() == Outline.FILL) return;

        onFace(m.box(), f, 1);
        double e = lod.lift; // Lets strips of neighbouring faces meet at the corner
        double t = PX * thickness * lod.width * switch (s.outline()) {
            case THIN, DASHED, OUTLINE_FILL -> 1;
            case POINTS -> 2.5;
            default -> 2;
        };
        t = Math.min(t, Math.min(w, h) / 3);
        boolean edge = contrast && lod.detail;
        int line = s.lineColor();
        // The contrast border is a half pixel strip just inside the line, blended so it stays subtle
        int dark = Colors.scaleAlpha(Colors.contrast(line), 0.55f);
        double d = edge ? Math.min(PX * 0.5, Math.min(w, h) / 2 - t) : 0;

        switch (s.outline()) {
            case CORNERS, POINTS -> {
                double lu = s.outline() == Outline.POINTS ? t : Math.max(t, w * 0.28), lv = s.outline() == Outline.POINTS ? t : Math.max(t, h * 0.28);
                corners(w, h, lu, lv, t, e, line);
                if (d > 0) cornerEdges(w, h, lu, lv, t, d, dark);
            }
            case DASHED -> dashes(w, h, t, e, line);
            case CHALK -> {
                if (lod.detail) chalk(m, f, w, h, t, line);
                else strips(w, h, t, e, line, 0);
            }
            default -> {
                double gap = notched ? 0.3 : 0;
                strips(w, h, t, e, line, gap);
                if (d > 0) inner(w, h, t, d, dark, gap);
            }
        }
    }

    /** Four edge strips. A gap leaves the middle of each edge open, which marks temporary markers. */
    private void strips(double w, double h, double t, double e, int c, double gap) {
        if (gap == 0) {
            rect(-e, -e, w + e, t, c);
            rect(-e, h - t, w + e, h + e, c);
            rect(-e, t, t, h - t, c);
            rect(w - t, t, w + e, h - t, c);
            return;
        }
        double gu0 = w * (1 - gap) / 2, gu1 = w - gu0, gv0 = h * (1 - gap) / 2, gv1 = h - gv0;
        rect(-e, -e, gu0, t, c);
        rect(gu1, -e, w + e, t, c);
        rect(-e, h - t, gu0, h + e, c);
        rect(gu1, h - t, w + e, h + e, c);
        rect(-e, t, t, gv0, c);
        rect(-e, gv1, t, h - t, c);
        rect(w - t, t, w + e, gv0, c);
        rect(w - t, gv1, w + e, h - t, c);
    }

    private void inner(double w, double h, double t, double d, int c, double gap) {
        double a = t + d;
        if (gap == 0) {
            rect(t, t, w - t, a, c);
            rect(t, h - a, w - t, h - t, c);
            rect(t, a, a, h - a, c);
            rect(w - a, a, w - t, h - a, c);
            return;
        }
        double gu0 = w * (1 - gap) / 2, gu1 = w - gu0, gv0 = h * (1 - gap) / 2, gv1 = h - gv0;
        rect(t, t, gu0, a, c);
        rect(gu1, t, w - t, a, c);
        rect(t, h - a, gu0, h - t, c);
        rect(gu1, h - a, w - t, h - t, c);
        rect(t, a, a, gv0, c);
        rect(t, gv1, a, h - a, c);
        rect(w - a, a, w - t, gv0, c);
        rect(w - a, gv1, w - t, h - a, c);
    }

    private void corners(double w, double h, double lu, double lv, double t, double e, int c) {
        for (int i = 0; i < 4; i++) {
            boolean r = (i & 1) != 0, b = (i & 2) != 0;
            corner(w, h, r, b, -e, -e, lu, t, c);
            if (lv > t) corner(w, h, r, b, -e, t, t, lv, c);
        }
    }

    private void cornerEdges(double w, double h, double lu, double lv, double t, double d, int c) {
        for (int i = 0; i < 4; i++) {
            boolean r = (i & 1) != 0, b = (i & 2) != 0;
            corner(w, h, r, b, t, t, lu + d, t + d, c);
            corner(w, h, r, b, t, t + d, t + d, lv + d, c);
            if (lu > t) corner(w, h, r, b, lu, 0, lu + d, t, c);
            else corner(w, h, r, b, t, 0, t + d, t, c);
            if (lv > t) corner(w, h, r, b, 0, lv, t, lv + d, c);
            else corner(w, h, r, b, 0, t, t, t + d, c);
        }
    }

    /** A rectangle given relative to one of the four corners. */
    private void corner(double w, double h, boolean right, boolean bottom, double u0, double v0, double u1, double v1, int c) {
        rect(right ? w - u1 : u0, bottom ? h - v1 : v0, right ? w - u0 : u1, bottom ? h - v0 : v1, c);
    }

    private void dashes(double w, double h, double t, double e, int c) {
        int nu = Math.max(1, (int) Math.round(w * 3)), nv = Math.max(1, (int) Math.round(h * 3));
        // Pattern per edge: half dash, gap, dash, gap ... half dash, so dashes join around corners
        for (int i = 0; i <= nu; i++) {
            double u0 = Math.max(-e, (i - 0.28) * w / nu), u1 = Math.min(w + e, (i + 0.28) * w / nu);
            rect(u0, -e, u1, t, c);
            rect(u0, h - t, u1, h + e, c);
        }
        for (int i = 0; i <= nv; i++) {
            double v0 = Math.max(t, (i - 0.28) * h / nv), v1 = Math.min(h - t, (i + 0.28) * h / nv);
            if (v1 <= v0) continue;
            rect(-e, v0, t, v1, c);
            rect(w - t, v0, w + e, v1, c);
        }
    }

    /** Rough strokes: every pixel along the edge gets its own width and strength, fixed by position so it never shimmers. */
    private void chalk(Marker m, Face f, double w, double h, double t, int c) {
        long seed = m.x() * 73428767L ^ m.y() * 912931L ^ m.z() * 42317861L ^ f.ordinal() * 7919L;
        int nu = Math.max(1, (int) Math.round(w * 16)), nv = Math.max(1, (int) Math.round(h * 16));
        for (int side = 0; side < 4; side++) {
            boolean horizontal = side < 2;
            int n = horizontal ? nu : nv;
            double step = (horizontal ? w : h) / n;
            for (int i = 0; i < n; i++) {
                if (notched && Math.abs(i + 0.5 - n / 2.0) < n * 0.15) continue;
                long r = mix(seed + side * 1000L + i);
                float strength = 0.55f + (r & 255) / 255f * 0.45f;
                if ((r >> 8 & 31) == 0) continue; // Tiny skips where the chalk missed
                double in = t * (0.65 + (r >> 16 & 255) / 255.0 * 0.5), off = PX * 0.25 * (r >> 24 & 255) / 255.0;
                int col = strength > 0.93f ? c : Colors.scaleAlpha(c, strength);
                double a0 = i * step, a1 = a0 + step;
                switch (side) {
                    case 0 -> rect(a0, off, a1, off + in, col);
                    case 1 -> rect(a0, h - off - in, a1, h - off, col);
                    case 2 -> rect(off, a0, off + in, a1, col);
                    default -> rect(w - off - in, a0, w - off, a1, col);
                }
            }
        }
    }

    private static long mix(long z) {
        z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
        z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
        return z ^ z >>> 31;
    }

    private void symbol(Marker m, Face f, Glyph g) {
        if (g == null) return;
        onFace(m.box(), f, 0);
        double w = faceWidth(), h = faceHeight(), size = Math.min(w, h) * 0.75;
        if (m.type() == MarkerType.NUMBER && m.number() > 9 && m.number() < 100) size *= 1.5; // Two digits leave room to spare
        glyph(g, w / 2, h / 2, size, m.style().symbolColor(), f.dy != 0 ? m.rotation() : 0);
    }

    private void point(Marker m) {
        Face f = m.face();
        Box plane = switch (f) { // A zero-thickness box through the hit point
            case UP, DOWN -> new Box(0, m.py(), 0, 1, m.py(), 1);
            case NORTH, SOUTH -> new Box(0, 0, m.pz(), 1, 1, m.pz());
            case WEST, EAST -> new Box(m.px(), 0, 0, m.px(), 1, 1);
        };
        onFace(plane, f, 0);
        double u = switch (f) {
            case UP, DOWN, SOUTH -> m.px();
            case NORTH -> 1 - m.px();
            case WEST -> m.pz();
            case EAST -> 1 - m.pz();
        };
        double v = switch (f) {
            case UP -> m.pz();
            case DOWN -> 1 - m.pz();
            default -> 1 - m.py();
        };
        Style s = m.style();
        glyph(pointGlyph(s.point()), u, v, s.pointSize() * Math.max(1, lod.width * 0.8), s.symbolColor(), 0);
    }

    static Glyph pointGlyph(PointShape shape) {
        return Glyphs.get(switch (shape) {
            case DOT -> "POINT_DOT";
            case RING -> "CIRCLE";
            case CROSS -> "CROSS";
            case PLUS -> "POINT_PLUS";
            case DIAMOND -> "DIAMOND";
        });
    }

    private void glyph(Glyph g, double cu, double cv, double size, int color, int rotation) {
        double unit = size / Glyphs.SIZE;
        if (contrast && lod.detail) {
            double keep = plane;
            plane += (face.dx + face.dy + face.dz) * lod.lift * 1.2;
            int dark = Colors.contrast(color);
            for (Rect r : g.edge()) glyphRect(r, cu, cv, unit, dark, rotation);
            plane = keep;
        }
        plane += (face.dx + face.dy + face.dz) * lod.lift * 1.6;
        for (Rect r : g.fill()) glyphRect(r, cu, cv, unit, color, rotation);
    }

    private void glyphRect(Rect r, double cu, double cv, double unit, int color, int rotation) {
        double half = Glyphs.SIZE / 2.0;
        double x0 = r.x0() - half, y0 = r.y0() - half, x1 = r.x1() - half, y1 = r.y1() - half;
        for (int i = 0; i < rotation; i++) { // Quarter turn clockwise: (x, y) -> (-y, x)
            double nx0 = -y1, ny0 = x0, nx1 = -y0, ny1 = x1;
            x0 = nx0;
            y0 = ny0;
            x1 = nx1;
            y1 = ny1;
        }
        rect(cu + x0 * unit, cv + y0 * unit, cu + x1 * unit, cv + y1 * unit, color);
    }

    /** The current sequence step: a chalk-white frame just outside the marker's own lines. */
    private void highlight(Marker m) {
        for (Face f : Face.ALL) {
            if (m.type() == MarkerType.POINT && f != m.face()) continue;
            onFace(m.box(), f, 2.2);
            double w = faceWidth(), h = faceHeight(), g = PX * 0.75, t = PX * lod.width;
            brackets(w + 2 * g, h + 2 * g, w * 0.36, h * 0.36, t, -g);
        }
    }

    private void brackets(double w, double h, double lu, double lv, double t, double shift) {
        int c = 0xFFF8FAFC;
        for (int i = 0; i < 4; i++) {
            boolean r = (i & 1) != 0, b = (i & 2) != 0;
            double u0 = r ? w - lu : 0, u1 = r ? w : lu, v0 = b ? h - t : 0, v1 = b ? h : t;
            rect(u0 + shift, v0 + shift, u1 + shift, v1 + shift, c);
            u0 = r ? w - t : 0;
            u1 = r ? w : t;
            v0 = b ? h - lv : t;
            v1 = b ? h - t : lv;
            rect(u0 + shift, v0 + shift, u1 + shift, v1 + shift, c);
        }
    }
}
