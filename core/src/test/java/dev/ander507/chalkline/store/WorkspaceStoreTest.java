package dev.ander507.chalkline.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.store.WorkspaceStore.LoadResult;
import dev.ander507.chalkline.store.WorkspaceStore.Status;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceStoreTest {
    @TempDir Path root;
    private final List<String> log = new ArrayList<>();
    private WorkspaceStore store;

    @BeforeEach
    void open() {
        store = new WorkspaceStore(root, log::add);
    }

    @AfterEach
    void shut() {
        store.close();
    }

    private UUID create() {
        return store.create("server", "example.org:25565", "Example").id();
    }

    private Path file(UUID id) {
        return root.resolve("worlds").resolve(id.toString()).resolve("workspace.json");
    }

    private List<Path> backups(UUID id) throws IOException {
        Path dir = root.resolve("backups").resolve(id.toString());
        if (!Files.exists(dir)) return List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.sorted().toList();
        }
    }

    /** A second instance, so nothing comes from memory. */
    private LoadResult reload(UUID id) {
        store.flush();
        try (WorkspaceStore fresh = new WorkspaceStore(root, log::add)) {
            return fresh.load(id);
        }
    }

    @Test
    void roundTripKeepsEverything() {
        UUID id = create();
        assertEquals(Status.NEW, store.load(id).status());
        Workspace.Snapshot s = Fixtures.rich();
        store.save(id, s);
        LoadResult r = reload(id);
        assertEquals(Status.OK, r.status());
        assertEquals(s, r.snapshot());
        assertNull(store.lastError());
        assertEquals(2, store.all().get(0).markers());
    }

    @Test
    void hundredThousandMarkersStayFast() {
        UUID id = create();
        Workspace.Snapshot s = Fixtures.markers(100_000);
        assertTimeout(Duration.ofSeconds(30), () -> {
            store.save(id, s);
            assertEquals(100_000, reload(id).snapshot().markers().size());
        });
    }

    @Test
    void corruptFileIsKeptAndSavingBlockedUntilResolved() throws IOException {
        UUID id = create();
        Files.createDirectories(file(id).getParent());
        Files.writeString(file(id), "not json {{{");
        assertEquals(Status.CORRUPT, store.load(id).status());
        store.save(id, Fixtures.rich());
        store.flush();
        assertEquals("not json {{{", Files.readString(file(id)));

        LoadResult fresh = store.resolve(id, null);
        assertEquals(Status.NEW, fresh.status());
        assertEquals("not json {{{", Files.readString(fresh.backups().get(0)));
        store.save(id, Fixtures.rich());
        assertEquals(Status.OK, reload(id).status());
    }

    @Test
    void truncatedFileCanBeRestoredFromBackup() throws IOException {
        UUID id = create();
        Workspace.Snapshot good = Fixtures.rich();
        store.save(id, good);
        store.flush();
        store.save(id, good); // Second write backs up the first
        store.flush();
        String text = Files.readString(file(id));
        Files.writeString(file(id), text.substring(0, text.length() / 2));
        LoadResult broken = store.load(id);
        assertEquals(Status.CORRUPT, broken.status());
        assertFalse(broken.backups().isEmpty());
        LoadResult restored = store.resolve(id, broken.backups().get(0));
        assertEquals(Status.OK, restored.status());
        assertEquals(good, restored.snapshot());
    }

    @Test
    void newerSchemaIsLeftAlone() throws IOException {
        UUID id = create();
        Files.createDirectories(file(id).getParent());
        String newer = "{\"schema\":99,\"markers\":[]}";
        Files.writeString(file(id), newer);
        assertEquals(Status.TOO_NEW, store.load(id).status());
        store.save(id, Workspace.Snapshot.EMPTY);
        store.flush();
        assertEquals(newer, Files.readString(file(id)));
    }

    @Test
    void brokenEntriesAreSkippedAndTheOriginalPreserved() throws IOException {
        UUID id = create();
        UUID profile = UUID.randomUUID(), marker = UUID.randomUUID();
        String ok = "{\"id\":\"%s\",\"pr\":\"" + profile + "\",\"ty\":\"BLOCK\",\"d\":\"minecraft:the_end\",\"at\":[%s]}";
        String json = "{\"schema\":1,\"profiles\":[{\"id\":\"" + profile + "\"}],\"markers\":["
                + ok.formatted(marker, "1,2,3") + ","
                + ok.formatted(marker, "4,5,6") + "," // duplicate id
                + ok.formatted(UUID.randomUUID(), "1e999,0,0") + ","
                + ok.formatted(UUID.randomUUID(), "NaN,0,0") + ","
                + ok.formatted(UUID.randomUUID(), "4294967296,0,0") + ","
                + ok.formatted(UUID.randomUUID(), "\"1\",0,0") + ","
                + "7,{\"id\":\"nope\"}]}";
        Files.createDirectories(file(id).getParent());
        Files.writeString(file(id), json);
        LoadResult r = store.load(id);
        assertEquals(Status.PARTIAL, r.status());
        assertEquals(7, r.skipped());
        assertEquals(1, r.snapshot().markers().size());
        assertTrue(r.snapshot().profiles().get(0).visible(), "missing fields take defaults");
        assertEquals(json, Files.readString(r.backups().get(0)));
    }

    @Test
    void version0OutlineColourIsMigrated() throws IOException {
        UUID id = create();
        UUID profile = UUID.randomUUID();
        Files.createDirectories(file(id).getParent());
        Files.writeString(file(id), "{\"schema\":0,\"styles\":[{\"color\":-16711936}],\"profiles\":[{\"id\":\"" + profile + "\"}],"
                + "\"markers\":[{\"id\":\"" + UUID.randomUUID() + "\",\"pr\":\"" + profile + "\",\"ty\":\"FACE\",\"d\":\"a:b\",\"at\":[0,0,0]}]}");
        LoadResult r = store.load(id);
        assertEquals(Status.OK, r.status());
        assertEquals(0xFF00FF00, r.snapshot().markers().get(0).style().lineColor());
    }

    @Test
    void queuedSavesCoalesceToTheNewest() throws InterruptedException {
        UUID a = create(), b = create();
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < 4; t++) {
            threads.add(Thread.ofPlatform().start(() -> {
                for (int i = 0; i < 50; i++) store.save(a, Fixtures.markers(i));
            }));
        }
        for (Thread t : threads) t.join();
        store.save(a, Fixtures.markers(7));
        store.save(b, Fixtures.markers(3));
        assertEquals(7, reload(a).snapshot().markers().size());
        assertEquals(3, reload(b).snapshot().markers().size());
    }

    @Test
    void outsideChangesAreBackedUpFirst() throws IOException {
        UUID id = create();
        store.save(id, Fixtures.markers(1));
        store.flush();
        String other = "{\"schema\":1,\"written\":\"by another instance\"}";
        Files.writeString(file(id), other);
        store.save(id, Fixtures.markers(2));
        store.flush();
        Path kept = backups(id).stream().filter(p -> p.getFileName().toString().startsWith("external-")).findFirst().orElseThrow();
        assertEquals(other, Files.readString(kept));
        assertEquals(2, reload(id).snapshot().markers().size());
    }

    @Test
    void backupsAreSpacedOutAndLimited() throws IOException {
        UUID id = create();
        for (int i = 0; i < 4; i++) {
            store.save(id, Fixtures.markers(i));
            store.flush();
        }
        assertEquals(1, backups(id).size(), "within ten minutes only the first replacement is backed up");
        for (int i = 0; i < 14; i++) {
            for (Path p : backups(id)) Files.setLastModifiedTime(p, FileTime.fromMillis(System.currentTimeMillis() - 3_600_000));
            store.save(id, Fixtures.markers(i));
            store.flush();
        }
        assertEquals(10, backups(id).size());
    }

    @Test
    void failedWriteIsReportedAndRetried() throws IOException {
        UUID id = create();
        Path dir = file(id).getParent();
        Files.writeString(dir, "a file where the folder should be");
        store.save(id, Fixtures.markers(2));
        store.flush();
        assertNotNull(store.lastError());
        assertEquals(2, store.load(id).snapshot().markers().size(), "unsaved data is still served");
        Files.delete(dir);
        store.flush();
        assertNull(store.lastError());
        assertEquals(2, reload(id).snapshot().markers().size());
    }

    @Test
    void worldsStayApartAndNeverAppearInClear() throws IOException {
        UUID server = create();
        UUID world = store.create("singleplayer", "example.org:25565", "Same key, other kind").id();
        assertEquals(List.of(server), store.candidates("server", "example.org:25565", "x").stream().map(WorkspaceStore.Info::id).toList());
        store.save(server, Fixtures.rich()); // Holds markers of two dimensions
        assertEquals(Status.NEW, reload(world).status());
        assertEquals(2, reload(server).snapshot().markers().stream().map(m -> m.dimension()).distinct().count());

        store.link(world, "server", "alias.example.org:25565");
        store.link(server, "server", "alias.example.org:25565");
        assertEquals(2, store.candidates("server", "alias.example.org:25565", "").size());
        store.unlink(world, "server", "alias.example.org:25565");
        assertEquals(1, store.candidates("server", "alias.example.org:25565", "").size());
        assertFalse(Files.readString(root.resolve("worlds/index.json")).contains("example.org"));
    }

    @Test
    void deleteMovesAsideAndBrokenIndexIsRebuilt() throws IOException {
        UUID gone = create(), kept = create();
        store.save(gone, Fixtures.markers(1));
        store.save(kept, Fixtures.markers(1));
        store.delete(gone);
        assertFalse(Files.exists(file(gone)));
        try (Stream<Path> s = Files.list(root.resolve("backups"))) {
            assertTrue(s.anyMatch(p -> p.getFileName().toString().startsWith("deleted-" + gone)));
        }
        Files.writeString(root.resolve("worlds/index.json"), "[");
        assertEquals(List.of(kept), store.all().stream().map(WorkspaceStore.Info::id).toList());
    }
}
