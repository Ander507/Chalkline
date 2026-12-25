package dev.ander507.chalkline.edit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Group;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.store.WorkspaceStore;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceTest {
    private final Profile profile = Profile.create("p", -1, 0, 0);
    private final Group group = Group.create(profile.id(), "g", -1, 0);

    private Marker marker(Expiry expiry) {
        return new Marker(UUID.randomUUID(), profile.id(), group.id(), MarkerType.BLOCK, "a:b", -40, 70, -1, Face.UP, 0, 0, 0, Box.FULL,
                0, Style.of(Outline.PRECISION, Symbol.NONE, 0), "", "", 0, true, false, 0, expiry);
    }

    private Workspace with(Marker... markers) {
        Workspace w = new Workspace();
        w.apply(Edit.create("p", profile));
        w.apply(Edit.create("g", group));
        for (Marker m : markers) w.apply(Edit.create("m", m));
        return w;
    }

    @Test
    void deletingAProfileWithContentUndoesInOneStep() {
        Marker m = marker(Expiry.NEVER);
        Workspace w = with(m);
        w.apply(new Edit("delete", List.of(new Change(m, null), new Change(group, null), new Change(profile, null))));
        assertNull(w.activeProfile());
        assertTrue(w.index("a:b").at(-40, 70, -1).isEmpty());
        w.undo();
        assertEquals(m, w.marker(m.id()));
        assertEquals(group, w.group(group.id()));
        assertEquals(List.of(m), w.index("a:b").at(-40, 70, -1));
        w.redo();
        assertTrue(w.markers().isEmpty());
        assertFalse(w.canRedo());
    }

    @Test
    void hidingAGroupOrProfileHidesAndRedrawsItsMarkers() {
        Marker m = marker(Expiry.NEVER);
        Workspace w = with(m);
        WorldIndex.Cell cell = w.index("a:b").cells().iterator().next();
        int before = cell.version;
        w.apply(Edit.update("hide", group, group.withVisible(false)));
        assertFalse(w.shown(m));
        assertTrue(cell.version > before);
        w.undo();
        assertTrue(w.shown(m));
        w.apply(Edit.update("hide", profile, profile.withVisible(false)));
        assertFalse(w.shown(m));
    }

    @Test
    void temporaryMarkersExpireAndStayGone() {
        Marker timed = marker(Expiry.in(60, 1000)), session = marker(Expiry.DISCONNECT), keep = marker(Expiry.NEVER);
        Workspace w = with(timed, session, keep);
        assertEquals(0, w.expire(60_999, false));
        assertEquals(1, w.expire(61_000, false));
        assertNotNull(w.marker(session.id()));
        assertEquals(1, w.expire(61_000, true));
        assertEquals(1, w.markers().size());
        w.undo(); // Undoes the last placement, not the expiry
        assertNull(w.marker(timed.id()));
    }

    @Test
    void expiryRunsOnAcrossARestart(@TempDir Path root) {
        Marker timed = marker(Expiry.in(60, 1000));
        try (WorkspaceStore store = new WorkspaceStore(root, s -> { })) {
            UUID id = store.create("server", "k", "n").id();
            store.save(id, with(timed).snapshot());
            Workspace back = new Workspace(store.load(id).snapshot());
            assertEquals(timed, back.marker(timed.id()));
            assertEquals(1, back.expire(120_000, false));
        }
    }

    @Test
    void historyLimitDropsTheOldestStep() {
        Workspace w = with();
        w.setHistoryLimit(1);
        w.apply(Edit.create("m", marker(Expiry.NEVER)));
        assertNotNull(w.undo());
        assertNull(w.undo());
        assertNotNull(w.profile(profile.id()));
    }
}
