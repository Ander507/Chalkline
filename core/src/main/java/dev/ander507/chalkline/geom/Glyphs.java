package dev.ander507.chalkline.geom;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Chalkline's pixel art, read from {@code assets/chalkline/glyphs.txt}. Each glyph is a 12x12 bitmap turned into a few
 * rectangles, so the same art works as plain quads in the world and as plain fills in the interface.
 */
public final class Glyphs {
    public static final int SIZE = 12;
    /** Layout of textures/mark/atlas.png, which tools/mark_atlas.py builds from the same file. */
    static final int CELL = 16, COLUMNS = 16, ROWS = 4;

    /** @param fill the shape; @param edge the one pixel border around it (coordinates -1..13) */
    public record Glyph(List<Rect> fill, List<Rect> edge) { }

    /** Half-open pixel rectangle. */
    public record Rect(int x0, int y0, int x1, int y1) { }

    private static final Glyph EMPTY = new Glyph(List.of(), List.of());
    private static final Map<String, Integer> CELLS = new HashMap<>();
    private static final Map<String, Glyph> GLYPHS = load();

    private static final String[] DIGITS = {
            "####.##.##.####", ".#.##..#..#.###", "###..#####..###", "###..####..####", "#.##.####..#..#",
            "####..###..####", "####..####.####", "###..#..#.#..#.", "####.#####.####", "####.####..####"};

    private Glyphs() { }

    public static Glyph get(String name) {
        return GLYPHS.getOrDefault(name, EMPTY);
    }

    public static boolean exists(String name) {
        return GLYPHS.containsKey(name);
    }

    /** Where a symbol sits in the atlas texture, or -1. Interface icons are not in it. */
    static int cell(String name) {
        return CELLS.getOrDefault(name, -1);
    }

    /** Texture coordinates u0, v0, u1, v1 of the 12 by 12 pixels of a symbol in the atlas. */
    public static float[] atlas(String name) {
        int cell = Math.max(0, cell(name)), x = cell % COLUMNS * CELL + 2, y = cell / COLUMNS * CELL + 2;
        float w = COLUMNS * CELL, h = ROWS * CELL;
        return new float[] {x / w, y / h, (x + SIZE) / w, (y + SIZE) / h};
    }

    /** For the interface: one to three digits, as large as fits the 12 pixel square. */
    public static Glyph number(int n) {
        String s = Integer.toString(Math.max(0, n));
        int scale = s.length() <= 1 ? 2 : 1;
        int width = (s.length() * 4 - 1) * scale;
        int left = (SIZE - width) / 2, top = (SIZE - 5 * scale) / 2;
        boolean[][] px = new boolean[SIZE][SIZE];
        for (int i = 0; i < s.length(); i++) {
            String d = DIGITS[s.charAt(i) - '0'];
            for (int j = 0; j < 15 * scale * scale; j++) {
                int dx = j % (3 * scale), dy = j / (3 * scale);
                if (d.charAt(dy / scale * 3 + dx / scale) != '#') continue;
                int x = left + i * 4 * scale + dx;
                if (x >= 0 && x < SIZE) px[top + dy][x] = true;
            }
        }
        return build(px);
    }

    private static Map<String, Glyph> load() {
        Map<String, Glyph> out = new HashMap<>();
        try (InputStream in = Glyphs.class.getResourceAsStream("/assets/chalkline/glyphs.txt")) {
            if (in == null) throw new IllegalStateException("glyphs.txt is missing from the jar");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line = r.readLine(); line != null; line = r.readLine()) {
                if (!line.startsWith("@")) continue;
                boolean[][] px = new boolean[SIZE][SIZE];
                for (int y = 0; y < SIZE; y++) {
                    String row = r.readLine();
                    if (row == null || row.length() != SIZE) throw new IllegalStateException("Bad glyph " + line);
                    for (int x = 0; x < SIZE; x++) px[y][x] = row.charAt(x) == '#';
                }
                String name = line.substring(1).trim();
                if (!name.startsWith("UI_") && !name.startsWith("POINT_")) CELLS.put(name, CELLS.size());
                out.put(name, build(px));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    private static Glyph build(boolean[][] px) {
        boolean[][] edge = new boolean[SIZE + 2][SIZE + 2];
        for (int y = 0; y < SIZE + 2; y++) {
            for (int x = 0; x < SIZE + 2; x++) {
                if (at(px, x - 1, y - 1)) continue;
                edge[y][x] = at(px, x - 2, y - 1) || at(px, x, y - 1) || at(px, x - 1, y - 2) || at(px, x - 1, y);
            }
        }
        return new Glyph(rects(px, 0), rects(edge, -1));
    }

    private static boolean at(boolean[][] px, int x, int y) {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE && px[y][x];
    }

    /** Greedy cover: widest run first, then extended downwards. */
    private static List<Rect> rects(boolean[][] source, int offset) {
        int n = source.length;
        boolean[][] left = new boolean[n][];
        for (int i = 0; i < n; i++) left[i] = source[i].clone();
        List<Rect> out = new ArrayList<>();
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (!left[y][x]) continue;
                int x1 = x;
                while (x1 < n && left[y][x1]) x1++;
                int y1 = y + 1;
                grow:
                while (y1 < n) {
                    for (int i = x; i < x1; i++) if (!left[y1][i]) break grow;
                    y1++;
                }
                for (int j = y; j < y1; j++) for (int i = x; i < x1; i++) left[j][i] = false;
                out.add(new Rect(x + offset, y + offset, x1 + offset, y1 + offset));
            }
        }
        return List.copyOf(out);
    }
}
