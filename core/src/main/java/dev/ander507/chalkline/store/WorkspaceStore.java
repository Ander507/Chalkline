package dev.ander507.chalkline.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Text;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Workspaces on disk. Saving happens on one background thread. The folder may be shared by several game installations,
 * so the index is re-read before every change and a file somebody else wrote is backed up before it is replaced.
 */
public final class WorkspaceStore implements AutoCloseable {
    private static final long BACKUP_INTERVAL = 10 * 60_000;
    private static final int KEPT_BACKUPS = 10;
    private static final String EXTERNAL = "external-";

    public record Info(UUID id, String name, long lastUsed, int markers) { }

    public enum Status { OK, NEW, PARTIAL, CORRUPT, TOO_NEW }

    /** @param backups newest first */
    public record LoadResult(Status status, Workspace.Snapshot snapshot, int skipped, List<Path> backups) { }

    private static final class Meta {
        String name = "";
        long lastUsed;
        int markers;
        final Set<String> links = new HashSet<>();
    }

    private final Path root;
    private final Consumer<String> log;
    private final Object indexLock = new Object();
    private final Object fileLock = new Object();
    /** SHA-256 of each workspace file as this instance last saw it. Guarded by fileLock. */
    private final Map<UUID, String> seen = new HashMap<>();

    // Guarded by "this"
    private final Map<UUID, Workspace.Snapshot> pending = new LinkedHashMap<>();
    private final Map<UUID, Workspace.Snapshot> failed = new LinkedHashMap<>();
    private final Set<UUID> blocked = new HashSet<>();
    private boolean writing;
    private boolean closed;
    private Thread thread;
    private volatile String lastError;

    public WorkspaceStore(Path root, Consumer<String> log) {
        this.root = root;
        this.log = log;
    }

    // ---- Index ----

    /** Workspaces linked to this world identity, most recently used first. */
    public List<Info> candidates(String kind, String key, String label) {
        String hash = identity(kind, key);
        synchronized (indexLock) {
            return infos(readIndex(), m -> m.links.contains(hash));
        }
    }

    public List<Info> all() {
        synchronized (indexLock) {
            return infos(readIndex(), m -> true);
        }
    }

    public Info create(String kind, String key, String name) {
        UUID id = UUID.randomUUID();
        Meta meta = new Meta();
        meta.name = Text.line(name, Text.NAME);
        meta.lastUsed = System.currentTimeMillis();
        meta.links.add(identity(kind, key));
        synchronized (indexLock) {
            Map<UUID, Meta> index = readIndex();
            index.put(id, meta);
            writeIndex(index);
        }
        return new Info(id, meta.name, meta.lastUsed, 0);
    }

    public void link(UUID workspace, String kind, String key) {
        change(workspace, m -> m.links.add(identity(kind, key)));
    }

    public void unlink(UUID workspace, String kind, String key) {
        change(workspace, m -> m.links.remove(identity(kind, key)));
    }

    public void rename(UUID workspace, String name) {
        change(workspace, m -> m.name = Text.line(name, Text.NAME));
    }

    public void touch(UUID workspace) {
        change(workspace, m -> m.lastUsed = System.currentTimeMillis());
    }

    /** Moves the workspace into the backups folder; nothing is erased. */
    public void delete(UUID workspace) {
        flush();
        synchronized (this) {
            pending.remove(workspace);
            failed.remove(workspace);
            blocked.remove(workspace);
        }
        synchronized (fileLock) {
            Path dir = folder(workspace);
            if (Files.exists(dir)) {
                try {
                    Path backups = Files.createDirectories(root.resolve("backups"));
                    Files.move(dir, backups.resolve("deleted-" + workspace + "-" + System.currentTimeMillis()));
                } catch (IOException e) {
                    fail("Could not delete workspace", e);
                    return;
                }
            }
            seen.remove(workspace);
        }
        synchronized (indexLock) {
            Map<UUID, Meta> index = readIndex();
            index.remove(workspace);
            writeIndex(index);
        }
    }

    private void change(UUID workspace, Consumer<Meta> change) {
        synchronized (indexLock) {
            Map<UUID, Meta> index = readIndex();
            Meta meta = index.get(workspace);
            if (meta == null) return;
            change.accept(meta);
            writeIndex(index);
        }
    }

    private static List<Info> infos(Map<UUID, Meta> index, Predicate<Meta> filter) {
        List<Info> out = new ArrayList<>();
        index.forEach((id, m) -> {
            if (filter.test(m)) out.add(new Info(id, m.name, m.lastUsed, m.markers));
        });
        out.sort(Comparator.comparingLong(Info::lastUsed).reversed());
        return out;
    }

    /** Only a hash is stored, so the files never list the servers somebody plays on. */
    private static String identity(String kind, String key) {
        return HexFormat.of().formatHex(digest().digest((kind + ':' + key).getBytes(StandardCharsets.UTF_8)));
    }

    private Path indexFile() {
        return root.resolve("worlds").resolve("index.json");
    }

    private Map<UUID, Meta> readIndex() {
        Map<UUID, Meta> out = new LinkedHashMap<>();
        boolean existed = Files.exists(indexFile());
        JsonObject o = SafeFiles.readConfig(indexFile(), log);
        if (o != null && o.get("workspaces") instanceof JsonArray list) {
            for (JsonElement e : list) {
                try {
                    JsonObject w = e.getAsJsonObject();
                    Meta m = new Meta();
                    m.name = Text.line(Codec.str(w, "name"), Text.NAME);
                    m.lastUsed = (long) Codec.num(w, "lastUsed", 0);
                    m.markers = (int) Codec.num(w, "markers", 0);
                    for (JsonElement link : w.getAsJsonArray("links")) m.links.add(link.getAsString());
                    out.put(Codec.id(w, "id"), m);
                } catch (RuntimeException bad) {
                    log.accept("Skipped a broken workspace index entry");
                }
            }
        } else if (existed) {
            recover(out);
        }
        return out;
    }

    /** The index was unreadable: list the folders again so the user can still open and relink them. */
    private void recover(Map<UUID, Meta> out) {
        try (Stream<Path> dirs = Files.list(root.resolve("worlds"))) {
            dirs.filter(Files::isDirectory).forEach(d -> {
                UUID id = Codec.idOrNull(d.getFileName().toString());
                if (id == null) return;
                Meta m = new Meta();
                m.name = "Recovered " + id.toString().substring(0, 8);
                out.put(id, m);
            });
            writeIndex(out);
        } catch (IOException e) {
            fail("Could not rebuild the workspace index", e);
        }
    }

    private void writeIndex(Map<UUID, Meta> index) {
        JsonArray list = new JsonArray();
        index.forEach((id, m) -> {
            JsonObject w = new JsonObject();
            w.addProperty("id", id.toString());
            w.addProperty("name", m.name);
            w.addProperty("lastUsed", m.lastUsed);
            w.addProperty("markers", m.markers);
            JsonArray links = new JsonArray();
            m.links.forEach(links::add);
            w.add("links", links);
            list.add(w);
        });
        JsonObject o = new JsonObject();
        o.addProperty("schema", Codec.SCHEMA);
        o.add("workspaces", list);
        try {
            SafeFiles.writeJson(indexFile(), o);
        } catch (IOException e) {
            fail("Could not save the workspace index", e);
        }
    }

    // ---- Loading ----

    public LoadResult load(UUID workspace) {
        flush();
        synchronized (this) {
            Workspace.Snapshot unsaved = failed.get(workspace);
            if (unsaved != null) return new LoadResult(Status.OK, unsaved, 0, backups(workspace));
        }
        synchronized (fileLock) {
            Path file = file(workspace);
            if (!Files.exists(file)) {
                block(workspace, false);
                return new LoadResult(Status.NEW, Workspace.Snapshot.EMPTY, 0, backups(workspace));
            }
            Status status;
            try {
                byte[] bytes = Files.readAllBytes(file);
                Codec.Decoded d = Codec.readWorkspace(new ByteArrayInputStream(bytes));
                if (d.skipped() > 0) Files.copy(file, SafeFiles.stamped(Files.createDirectories(backupDir(workspace)), "partial-"));
                seen.put(workspace, HexFormat.of().formatHex(digest().digest(bytes)));
                block(workspace, false);
                return new LoadResult(d.skipped() > 0 ? Status.PARTIAL : Status.OK, d.snapshot(), d.skipped(), backups(workspace));
            } catch (Codec.TooNewException e) {
                status = Status.TOO_NEW;
            } catch (IOException | RuntimeException | StackOverflowError e) {
                status = Status.CORRUPT;
                log.accept("Workspace file cannot be read: " + e.getClass().getSimpleName());
            }
            block(workspace, true);
            return new LoadResult(status, Workspace.Snapshot.EMPTY, 0, backups(workspace));
        }
    }

    /** Restores a backup, or starts empty when null. The unreadable file is kept among the backups. */
    public LoadResult resolve(UUID workspace, Path backupOrNull) {
        synchronized (fileLock) {
            Path file = file(workspace);
            try {
                if (Files.exists(file)) Files.move(file, SafeFiles.stamped(Files.createDirectories(backupDir(workspace)), "corrupt-"));
                if (backupOrNull != null) {
                    Files.createDirectories(file.getParent());
                    Files.copy(backupOrNull, file, StandardCopyOption.REPLACE_EXISTING);
                }
                seen.remove(workspace);
                block(workspace, false);
            } catch (IOException e) {
                fail("Could not restore the workspace", e); // Stays blocked
                return new LoadResult(Status.CORRUPT, Workspace.Snapshot.EMPTY, 0, backups(workspace));
            }
        }
        return load(workspace);
    }

    private synchronized void block(UUID workspace, boolean value) {
        if (value) {
            blocked.add(workspace);
            pending.remove(workspace);
        } else {
            blocked.remove(workspace);
        }
    }

    // ---- Saving ----

    /** Queues a save; an older snapshot of the same workspace that has not been written yet is dropped. */
    public synchronized void save(UUID workspace, Workspace.Snapshot snapshot) {
        if (closed) throw new IllegalStateException("store is closed");
        if (blocked.contains(workspace)) {
            log.accept("Not saving over an unreadable workspace file");
            return;
        }
        requeueFailed();
        pending.put(workspace, snapshot);
        if (thread == null) {
            thread = new Thread(this::writeLoop, "Chalkline saving");
            thread.setDaemon(true);
            thread.start();
        }
        notifyAll();
    }

    private void requeueFailed() {
        failed.forEach(pending::putIfAbsent);
        failed.clear();
    }

    /** Null when the last write worked. */
    public String lastError() {
        return lastError;
    }

    /** Blocks until everything queued has been tried once. */
    public synchronized void flush() {
        if (thread == null || closed) return;
        requeueFailed();
        notifyAll();
        boolean interrupted = false;
        while (!pending.isEmpty() || writing) {
            try {
                wait();
            } catch (InterruptedException e) {
                interrupted = true; // Losing data is worse than a late interrupt
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
    }

    @Override
    public void close() {
        flush();
        synchronized (this) {
            closed = true;
            notifyAll();
        }
    }

    private void writeLoop() {
        while (true) {
            UUID id;
            Workspace.Snapshot snapshot;
            synchronized (this) {
                while (pending.isEmpty()) {
                    if (closed) return;
                    try {
                        wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                id = pending.keySet().iterator().next();
                snapshot = pending.remove(id);
                writing = true;
            }
            boolean ok = false;
            try {
                write(id, snapshot);
                ok = true;
            } catch (IOException | RuntimeException e) {
                fail("Could not save", e);
            } finally {
                synchronized (this) {
                    if (!ok && !pending.containsKey(id)) failed.put(id, snapshot);
                    writing = false;
                    notifyAll();
                }
            }
        }
    }

    private void write(UUID id, Workspace.Snapshot snapshot) throws IOException {
        synchronized (fileLock) {
            synchronized (this) {
                if (blocked.contains(id)) return;
            }
            Path file = file(id);
            if (Files.exists(file)) {
                Path dir = Files.createDirectories(backupDir(id));
                if (!HexFormat.of().formatHex(digest().digest(Files.readAllBytes(file))).equals(seen.get(id))) {
                    Files.copy(file, SafeFiles.stamped(dir, EXTERNAL));
                    log.accept("The workspace file was changed by something else; kept that version as a backup");
                    prune(id, true);
                }
                if (backupDue(id)) {
                    Files.copy(file, SafeFiles.stamped(dir, ""));
                    prune(id, false);
                }
            }
            MessageDigest digest = digest();
            SafeFiles.writeAtomic(file, out -> Codec.writeWorkspace(new DigestOutputStream(out, digest), snapshot));
            seen.put(id, HexFormat.of().formatHex(digest.digest()));
        }
        lastError = null;
        change(id, m -> m.markers = snapshot.markers().size());
    }

    private boolean backupDue(UUID id) throws IOException {
        List<Path> regular = regularBackups(id);
        return regular.isEmpty()
                || System.currentTimeMillis() - Files.getLastModifiedTime(regular.get(0)).toMillis() >= BACKUP_INTERVAL;
    }

    private List<Path> regularBackups(UUID id) {
        return backups(id).stream().filter(p -> Character.isDigit(p.getFileName().toString().charAt(0))).toList();
    }

    private void prune(UUID id, boolean external) throws IOException {
        List<Path> list = external ? backups(id).stream().filter(p -> p.getFileName().toString().startsWith(EXTERNAL)).toList() : regularBackups(id);
        for (int i = KEPT_BACKUPS; i < list.size(); i++) Files.deleteIfExists(list.get(i));
    }

    /** Newest first by the time in the file name, whatever its prefix. */
    private List<Path> backups(UUID id) {
        Path dir = backupDir(id);
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.toString().endsWith(".json"))
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString().replaceFirst("^[a-z]+-", "")).reversed())
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path folder(UUID id) {
        return root.resolve("worlds").resolve(id.toString());
    }

    private Path file(UUID id) {
        return folder(id).resolve("workspace.json");
    }

    private Path backupDir(UUID id) {
        return root.resolve("backups").resolve(id.toString());
    }

    private void fail(String what, Exception e) {
        lastError = what + ": " + e.getClass().getSimpleName();
        log.accept(lastError);
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }
}
