package dev.ander507.chalkline.edit;

import dev.ander507.chalkline.model.Waypoint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Waypoints of one dimension in columns of 256 by 256 blocks, so that only nearby ones are looked at. */
public final class WaypointIndex {
    private static final int SHIFT = 8;
    private final Map<Long, List<Waypoint>> columns = new HashMap<>();
    private int size;

    private static long key(int cx, int cz) {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    void add(Waypoint w) {
        columns.computeIfAbsent(key(w.x() >> SHIFT, w.z() >> SHIFT), k -> new ArrayList<>(2)).add(w);
        size++;
    }

    void remove(Waypoint w) {
        long key = key(w.x() >> SHIFT, w.z() >> SHIFT);
        List<Waypoint> list = columns.get(key);
        if (list == null || !list.removeIf(o -> o.id().equals(w.id()))) return;
        size--;
        if (list.isEmpty()) columns.remove(key);
    }

    public int size() {
        return size;
    }

    /** Everything in columns that touch the square around a position. The caller checks the exact distance. */
    public void near(double x, double z, double range, Consumer<Waypoint> out) {
        int x0 = (int) Math.floor((x - range) / (1 << SHIFT)), x1 = (int) Math.floor((x + range) / (1 << SHIFT));
        int z0 = (int) Math.floor((z - range) / (1 << SHIFT)), z1 = (int) Math.floor((z + range) / (1 << SHIFT));
        if ((x1 - x0 + 1L) * (z1 - z0 + 1L) > columns.size()) { // Cheaper to walk what exists
            for (List<Waypoint> list : columns.values()) {
                Waypoint first = list.get(0);
                int cx = first.x() >> SHIFT, cz = first.z() >> SHIFT;
                if (cx >= x0 && cx <= x1 && cz >= z0 && cz <= z1) list.forEach(out);
            }
            return;
        }
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                List<Waypoint> list = columns.get(key(cx, cz));
                if (list != null) list.forEach(out);
            }
        }
    }
}
