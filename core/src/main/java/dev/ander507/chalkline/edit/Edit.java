package dev.ander507.chalkline.edit;

import dev.ander507.chalkline.model.Entity;
import java.util.ArrayList;
import java.util.List;

/** One undoable step. {@code nameKey} is a translation key such as "chalkline.edit.add_marker". */
public record Edit(String nameKey, List<Change> changes) {
    public Edit {
        changes = List.copyOf(changes);
    }

    public static Edit create(String nameKey, Entity e) {
        return new Edit(nameKey, List.of(new Change(null, e)));
    }

    public static Edit update(String nameKey, Entity before, Entity after) {
        return new Edit(nameKey, List.of(new Change(before, after)));
    }

    /** Applied in reverse order, so groups come back before the markers inside them. */
    public Edit inverse() {
        List<Change> list = new ArrayList<>(changes.size());
        for (int i = changes.size() - 1; i >= 0; i--) list.add(changes.get(i).inverse());
        return new Edit(nameKey, list);
    }
}
