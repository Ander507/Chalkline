package dev.ander507.chalkline.store;

import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Note;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.PracticeSession;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.Waypoint;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class Fixtures {
    static final String OVERWORLD = "minecraft:overworld";
    static final Profile PROFILE = Profile.create("Main", 0xFF22C55E, 1000, 0);
    static final Group GROUP = Group.create(PROFILE.id(), "Traps", 0xFFEF4444, 0);

    private Fixtures() { }

    static Marker marker(MarkerType type, int x, int y, int z, Face face) {
        return new Marker(UUID.randomUUID(), PROFILE.id(), GROUP.id(), type, OVERWORLD, x, y, z, face, 0.25f, 1f, 0.75f, Box.FULL, 0,
                Style.of(Outline.CONTOUR, Symbol.CHECK, 0x22C55E), "", "", 0, true, false, 1234, Expiry.NEVER);
    }

    static Waypoint waypoint(String name, int x, int y, int z) {
        return new Waypoint(UUID.randomUUID(), null, "", Waypoint.Category.PLACE, name, "", OVERWORLD, x, y, z, 0xFF35D5E8, Symbol.PIN, true,
                Waypoint.Detail.DEFAULT, 0, Expiry.NEVER, 5);
    }

    /** One of everything, with non-default values where they could get lost. */
    static Workspace.Snapshot rich() {
        Marker detailed = new Marker(UUID.randomUUID(), PROFILE.id(), GROUP.id(), MarkerType.NUMBER, "mod:cave", -29_999_999, -64,
                29_999_999, Face.DOWN, 0.125f, 0.25f, 0.375f, Box.of(0, 0, 0, 1, 0.5, 1), 3,
                Style.of(Outline.CHALK, Symbol.SKULL, 0x123456).withLabel(2f, false, true), "Drop", "careful", 12, false, true, 99,
                new Expiry(Expiry.Kind.TIME, 4_102_444_800_000L));
        Route route = new Route(UUID.randomUUID(), PROFILE.id(), null, OVERWORLD, "Way", List.of(
                new Route.Point(-0.5, 64.01, 3.25, "start"), new Route.Point(100, 70, -100, "")), 0xFF22D3EE, 3, dev.ander507.chalkline.model.RouteStyle.ARROWS, true, true, true, false, true, 5);
        Sequence sequence = new Sequence(UUID.randomUUID(), PROFILE.id(), "Run", "fast",
                List.of(new Sequence.Step("jump", detailed.id()), new Sequence.Step("wait", null)), 6);
        Note note = new Note(UUID.randomUUID(), "n", "line one\nline two", OVERWORLD, 1, 2, 3, 7, 8);
        Note placeless = new Note(UUID.randomUUID(), "m", "", null, 0, 0, 0, 7, 8);
        PracticeSession session = new PracticeSession(UUID.randomUUID(), "s", "", List.of(new PracticeSession.Attempt(true, 1500, 9),
                new PracticeSession.Attempt(false, 0, 10)), 11);
        return new Workspace.Snapshot(PROFILE.id(), GROUP.id(), List.of(PROFILE), List.of(GROUP),
                List.of(marker(MarkerType.BLOCK, 0, 0, 0, Face.UP), detailed), List.of(route), List.of(sequence), List.of(note, placeless), List.of(session),
                List.of(waypoint("Spawn", 12, 64, -30), new Waypoint(UUID.randomUUID(), PROFILE.id(), "Traps", Waypoint.Category.TRAP, "Pit", "deep", "minecraft:the_nether",
                        -5, 70, 9, 0xFFFF5C64, Symbol.TRAP, false, Waypoint.Detail.DETAILED, 2048, new Expiry(Expiry.Kind.TIME, 4_102_444_800_000L), 77)));
    }

    static Workspace.Snapshot markers(int count) {
        List<Marker> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) list.add(marker(MarkerType.BLOCK, i % 500, 64, i / 500, Face.UP));
        return new Workspace.Snapshot(PROFILE.id(), null, List.of(PROFILE), List.of(GROUP), list, List.of(), List.of(), List.of(), List.of(), List.of());
    }
}
