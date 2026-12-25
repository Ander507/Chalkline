package dev.ander507.chalkline.edit;

import dev.ander507.chalkline.geom.Cells;
import dev.ander507.chalkline.geom.RouteMesher;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Route;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.ArrayList;
import java.util.function.Consumer;

/** Markers and routes of one dimension, grouped by 32-block cell. */
public final class WorldIndex {
    public static final class Cell {
        public final long key;
        public final Map<UUID, Marker> markers = new LinkedHashMap<>();
        public final Map<UUID, Route> routes = new LinkedHashMap<>();
        /** Goes up whenever something in the cell needs redrawing. */
        public int version;

        Cell(long key) {
            this.key = key;
        }

        boolean isEmpty() {
            return markers.isEmpty() && routes.isEmpty();
        }
    }

    private final Map<Long, Cell> cells = new HashMap<>();
    private final Map<Long, List<Marker>> byBlock = new HashMap<>();
    private int structure;

    /** Goes up when cells appear or disappear. */
    public int structureVersion() {
        return structure;
    }

    public Cell cell(long key) {
        return cells.get(key);
    }

    public Collection<Cell> cells() {
        return cells.values();
    }

    public List<Marker> at(int x, int y, int z) {
        return byBlock.getOrDefault(blockKey(x, y, z), List.of());
    }

    static long blockKey(int x, int y, int z) {
        return (long) (x & 0x3FFFFFF) << 38 | (long) (z & 0x3FFFFFF) << 12 | y & 0xFFF;
    }

    void add(Marker m) {
        Cell c = getOrCreate(cellOf(m));
        c.markers.put(m.id(), m);
        c.version++;
        byBlock.computeIfAbsent(blockKey(m.x(), m.y(), m.z()), k -> new ArrayList<>(2)).add(m);
        redrawAround(m);
    }

    void remove(Marker m) {
        long key = blockKey(m.x(), m.y(), m.z());
        List<Marker> list = byBlock.get(key);
        if (list != null) {
            list.removeIf(o -> o.id().equals(m.id()));
            if (list.isEmpty()) byBlock.remove(key);
        }
        Cell c = cells.get(cellOf(m));
        if (c != null && c.markers.remove(m.id()) != null) touched(c);
        redrawAround(m);
    }

    void add(Route r) {
        forEachCell(r, key -> {
            Cell c = getOrCreate(key);
            c.routes.put(r.id(), r);
            c.version++;
        });
    }

    void remove(Route r) {
        forEachCell(r, key -> {
            Cell c = cells.get(key);
            if (c != null && c.routes.remove(r.id()) != null) touched(c);
        });
    }

    void redraw(Marker m) {
        Cell c = cells.get(cellOf(m));
        if (c != null) c.version++;
        redrawAround(m);
    }

    /** Block and face marks join with their neighbours, which may lie in the next cell. */
    private void redrawAround(Marker m) {
        if (m.type() != MarkerType.BLOCK && m.type() != MarkerType.FACE) return;
        long own = cellOf(m);
        long last = own;
        for (int i = 0; i < 27; i++) {
            long key = Cells.key(m.x() + i / 9 - 1 >> Cells.SHIFT, m.y() + i / 3 % 3 - 1 >> Cells.SHIFT, m.z() + i % 3 - 1 >> Cells.SHIFT);
            if (key == own || key == last) continue;
            last = key;
            Cell c = cells.get(key);
            if (c != null) c.version++;
        }
    }

    void redraw(Route r) {
        forEachCell(r, key -> {
            Cell c = cells.get(key);
            if (c != null) c.version++;
        });
    }

    private static long cellOf(Marker m) {
        return Cells.key(m.x() >> Cells.SHIFT, m.y() >> Cells.SHIFT, m.z() >> Cells.SHIFT);
    }

    private Cell getOrCreate(long key) {
        Cell c = cells.get(key);
        if (c == null) {
            c = new Cell(key);
            cells.put(key, c);
            structure++;
        }
        return c;
    }

    private void touched(Cell c) {
        c.version++;
        if (c.isEmpty()) {
            cells.remove(c.key);
            structure++;
        }
    }

    private static void forEachCell(Route r, Consumer<Long> visit) {
        for (Route.Point p : r.points()) visit.accept(Cells.key(Cells.coord(p.x()), Cells.coord(p.y()), Cells.coord(p.z())));
        for (int s = 0; s < r.segments(); s++) {
            Route.Point a = r.points().get(s), b = r.segmentEnd(s);
            if (RouteMesher.drawable(a, b)) Cells.along(a, b, visit::accept);
        }
    }
}
