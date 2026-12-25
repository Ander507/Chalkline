package dev.ander507.chalkline.model;

import java.util.List;
import java.util.UUID;

/** An ordered list of instructions the player steps through by hand. */
public record Sequence(UUID id, UUID profileId, String name, String description, List<Step> steps, long created) implements Entity {
    public static final int MAX_STEPS = 500;

    /** @param markerId marker to highlight during this step, or null */
    public record Step(String text, UUID markerId) {
        public Step {
            text = Text.line(text, Text.LINE);
        }
    }

    public Sequence {
        name = Text.line(name, Text.NAME);
        description = Text.line(description, Text.LINE);
        steps = List.copyOf(steps);
    }

    public Sequence withText(String name, String description) {
        return new Sequence(id, profileId, name, description, steps, created);
    }

    public Sequence withSteps(List<Step> v) {
        return new Sequence(id, profileId, name, description, v, created);
    }

    public Sequence withParent(UUID id, UUID profileId) {
        return new Sequence(id, profileId, name, description, steps, created);
    }
}
