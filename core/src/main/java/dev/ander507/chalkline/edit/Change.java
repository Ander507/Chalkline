package dev.ander507.chalkline.edit;

import dev.ander507.chalkline.model.Entity;

/** Before is null for something new, after is null for something deleted. */
public record Change(Entity before, Entity after) {
    public Change {
        if (before == null && after == null) throw new IllegalArgumentException("empty change");
        if (before != null && after != null && (!before.id().equals(after.id()) || before.getClass() != after.getClass())) {
            throw new IllegalArgumentException("a change must keep id and type");
        }
    }

    public Change inverse() {
        return new Change(after, before);
    }
}
