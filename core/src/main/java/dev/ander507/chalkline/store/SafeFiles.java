package dev.ander507.chalkline.store;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

/** File writing that never leaves a half-written file behind. */
public final class SafeFiles {
    @FunctionalInterface
    public interface IOConsumer<T> {
        void accept(T value) throws IOException;
    }

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private SafeFiles() { }

    /** Writes to a temporary file in the same folder, syncs it and renames it over the target. */
    public static void writeAtomic(Path target, IOConsumer<OutputStream> body) throws IOException {
        Path dir = target.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path tmp = Files.createTempFile(dir, target.getFileName().toString(), ".tmp");
        try {
            try (FileChannel ch = FileChannel.open(tmp, StandardOpenOption.WRITE)) {
                OutputStream out = new FilterOutputStream(new BufferedOutputStream(Channels.newOutputStream(ch), 1 << 16)) {
                    @Override
                    public void write(byte[] b, int off, int len) throws IOException {
                        out.write(b, off, len);
                    }

                    @Override
                    public void close() throws IOException {
                        flush(); // A body closing its writer must not close the channel before the sync
                    }
                };
                body.accept(out);
                out.flush();
                ch.force(true);
            }
            replace(tmp, target);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static void replace(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException atomicFailed) {
            // Some file systems cannot do it, and Windows refuses while a scanner holds the target open
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** A path in {@code dir} named after the current time that does not exist yet. */
    static Path stamped(Path dir, String prefix) {
        String base = prefix + STAMP.format(LocalDateTime.now());
        Path p = dir.resolve(base + ".json");
        for (int i = 1; Files.exists(p); i++) p = dir.resolve(base + "-" + i + ".json");
        return p;
    }

    static void writeJson(Path file, JsonObject json) throws IOException {
        byte[] bytes = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create().toJson(json).getBytes(StandardCharsets.UTF_8);
        writeAtomic(file, out -> out.write(bytes));
    }

    /**
     * Reads a small configuration file. A file that cannot be understood is renamed, so the user can get it back, and
     * null is returned as for a missing file.
     */
    static JsonObject readConfig(Path file, Consumer<String> log) {
        if (!Files.exists(file)) return null;
        try {
            JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (o.get("schema").getAsInt() <= Codec.SCHEMA) return o;
        } catch (IOException | RuntimeException | StackOverflowError e) {
            log.accept("Could not read " + file.getFileName() + ": " + e.getClass().getSimpleName());
        }
        String name = file.getFileName().toString().replace(".json", "");
        Path aside = stamped(file.toAbsolutePath().getParent(), name + ".corrupt-");
        try {
            Files.move(file, aside);
            log.accept("Kept the unreadable file as " + aside.getFileName() + " and started with defaults");
        } catch (IOException e) {
            log.accept("Could not move " + file.getFileName() + " aside: " + e.getMessage());
        }
        return null;
    }
}
