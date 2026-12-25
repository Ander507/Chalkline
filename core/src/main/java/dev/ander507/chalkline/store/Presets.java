package dev.ander507.chalkline.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.PointShape;
import dev.ander507.chalkline.model.Preset;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** The user's marking tools, their order and which of them sit on the wheel. Every change is saved at once. */
public final class Presets {
    public static final int MAX_WHEEL = 12;

    private static final List<Preset> DEFAULTS = List.of(
            builtIn("danger", MarkerType.BLOCK, Outline.HYBRID, Symbol.WARNING, 0xFF5C64),
            builtIn("safe", MarkerType.BLOCK, Outline.HYBRID, Symbol.CHECK, 0x42D68A),
            builtIn("trigger", MarkerType.BLOCK, Outline.CONTOUR, Symbol.LEVER, 0xFFD45A),
            builtIn("water", MarkerType.BLOCK, Outline.SURFACE, Symbol.DROPLET, 0x579DFF),
            pointed(builtIn("pearl", MarkerType.POINT, Outline.MINIMAL, Symbol.PEARL, 0xAB83FF), PointShape.RING),
            builtIn("break", MarkerType.BLOCK, Outline.DASHED, Symbol.BREAK, 0xFF914D),
            builtIn("reference", MarkerType.BLOCK, Outline.PRECISION, Symbol.NONE, 0xF1F5F9),
            builtIn("route", MarkerType.FACE, Outline.MINIMAL, Symbol.ARROW, 0x35D5E8),
            builtIn("custom", MarkerType.BLOCK, Outline.CHALK, Symbol.NONE, 0xF879B8),
            builtIn("alternative", MarkerType.BLOCK, Outline.BRACKETS, Symbol.NONE, 0x94A3B8));

    private final Path file;
    private final Consumer<String> log;
    private final List<Preset> list = new ArrayList<>();
    private final List<UUID> wheel = new ArrayList<>();

    public Presets(Path root, Consumer<String> log) {
        file = root.resolve("presets.json");
        this.log = log;
        load();
    }

    private static Preset builtIn(String key, MarkerType type, Outline outline, Symbol symbol, int rgb) {
        UUID id = UUID.nameUUIDFromBytes(("chalkline:preset:" + key).getBytes(StandardCharsets.UTF_8));
        return new Preset(id, "@chalkline.preset." + key, type, Style.of(outline, symbol, rgb), "", 0);
    }

    private static Preset pointed(Preset p, PointShape shape) {
        return p.withStyle(p.style().withPoint(shape));
    }

    private void load() {
        JsonObject o = SafeFiles.readConfig(file, log);
        if (o != null && o.get("presets") instanceof JsonArray entries) {
            for (JsonElement e : entries) {
                try {
                    Preset p = Codec.preset(e.getAsJsonObject());
                    if (find(p.id()) == null) list.add(p);
                } catch (RuntimeException bad) {
                    log.accept("Skipped a broken preset");
                }
            }
            if (o.get("wheel") instanceof JsonArray slots) {
                List<UUID> ids = new ArrayList<>();
                for (JsonElement e : slots) ids.add(e.isJsonPrimitive() ? Codec.idOrNull(e.getAsString()) : null);
                fillWheel(ids);
            }
        } else {
            list.addAll(DEFAULTS);
            fillWheel(DEFAULTS.stream().map(Preset::id).toList());
        }
    }

    public List<Preset> all() {
        return List.copyOf(list);
    }

    public List<UUID> wheel() {
        return List.copyOf(wheel);
    }

    /** Unknown and repeated ids are dropped, as is anything past the twelfth slot. */
    public void setWheel(List<UUID> slots) {
        fillWheel(slots);
        save();
    }

    private void fillWheel(List<UUID> slots) {
        LinkedHashSet<UUID> out = new LinkedHashSet<>();
        for (UUID id : slots) if (id != null && find(id) != null && out.size() < MAX_WHEEL) out.add(id);
        wheel.clear();
        wheel.addAll(out);
    }

    public Preset find(UUID id) {
        for (Preset p : list) if (p.id().equals(id)) return p;
        return null;
    }

    public void add(Preset p) {
        if (find(p.id()) != null) p = p.withId(UUID.randomUUID());
        list.add(p);
        save();
    }

    public void update(Preset p) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(p.id())) {
                list.set(i, p);
                save();
                return;
            }
        }
    }

    public void remove(UUID id) {
        if (list.removeIf(p -> p.id().equals(id))) {
            wheel.remove(id);
            save();
        }
    }

    public void move(UUID id, int index) {
        Preset p = find(id);
        if (p == null) return;
        list.remove(p);
        list.add(Math.max(0, Math.min(index, list.size())), p);
        save();
    }

    /** Restores the built-in presets and the wheel. Presets the user made are kept after them. */
    public void resetDefaults() {
        List<Preset> own = new ArrayList<>(list);
        own.removeIf(p -> DEFAULTS.stream().anyMatch(d -> d.id().equals(p.id())));
        list.clear();
        list.addAll(DEFAULTS);
        list.addAll(own);
        setWheel(DEFAULTS.stream().map(Preset::id).toList());
    }

    public void save() {
        JsonObject o = new JsonObject();
        o.addProperty("schema", Codec.SCHEMA);
        JsonArray entries = new JsonArray();
        for (Preset p : list) entries.add(Codec.encode(p));
        o.add("presets", entries);
        JsonArray slots = new JsonArray();
        for (UUID id : wheel) slots.add(id.toString());
        o.add("wheel", slots);
        try {
            SafeFiles.writeJson(file, o);
        } catch (IOException e) {
            log.accept("Could not save presets: " + e.getClass().getSimpleName());
        }
    }
}
