package dev.ander507.chalkline.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ander507.chalkline.model.Text;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Named colour sets. Built-in names start with '@' and are translation keys; only the user's palettes are saved. */
public final class Palettes {
    public static final int MAX_COLORS = 64;

    public record NamedColor(String name, int argb) {
        public NamedColor {
            name = Text.line(name, Text.NAME);
        }
    }

    public record Palette(String name, List<NamedColor> colors) {
        public Palette {
            name = Text.line(name, Text.NAME);
            colors = List.copyOf(colors.subList(0, Math.min(colors.size(), MAX_COLORS)));
        }
    }

    private static final List<Palette> BUILT_IN = List.of(
            palette("default", "red", 0xFF5C64, "orange", 0xFF914D, "yellow", 0xFFD45A, "green", 0x42D68A, "cyan", 0x35D5E8,
                    "blue", 0x579DFF, "purple", 0xAB83FF, "pink", 0xF879B8, "white", 0xF1F5F9, "grey", 0x94A3B8),
            palette("muted", "red", 0xC96A6E, "orange", 0xC98A63, "yellow", 0xCDB36A, "green", 0x6FAE8B, "cyan", 0x6AAEB8,
                    "blue", 0x7393C4, "purple", 0x9582BF, "pink", 0xBF7D9F, "white", 0xD3D8DE, "grey", 0x7F8A99),
            palette("okabe_ito", "black", 0x000000, "orange", 0xE69F00, "sky_blue", 0x56B4E9, "bluish_green", 0x009E73,
                    "yellow", 0xF0E442, "blue", 0x0072B2, "vermillion", 0xD55E00, "reddish_purple", 0xCC79A7),
            palette("high_contrast", "white", 0xFFFFFF, "black", 0x000000, "yellow", 0xFFFF00, "cyan", 0x00FFFF,
                    "magenta", 0xFF00FF, "red", 0xFF0000, "green", 0x00FF00, "blue", 0x0000FF));

    private final Path file;
    private final Consumer<String> log;
    private final List<Palette> own = new ArrayList<>();

    public Palettes(Path root, Consumer<String> log) {
        file = root.resolve("palettes.json");
        this.log = log;
        JsonObject o = SafeFiles.readConfig(file, log);
        if (o == null || !(o.get("palettes") instanceof JsonArray entries)) return;
        for (JsonElement e : entries) {
            try {
                Palette p = decode(e.getAsJsonObject());
                if (!p.name().isEmpty() && find(p.name()) == null) own.add(p);
            } catch (RuntimeException bad) {
                log.accept("Skipped a broken palette");
            }
        }
    }

    private static Palette palette(String key, Object... pairs) {
        List<NamedColor> colors = new ArrayList<>();
        for (int i = 0; i < pairs.length; i += 2) colors.add(new NamedColor("@chalkline.color." + pairs[i], 0xFF000000 | (Integer) pairs[i + 1]));
        return new Palette("@chalkline.palette." + key, colors);
    }

    static JsonObject encode(Palette p) {
        JsonObject o = new JsonObject();
        o.addProperty("n", p.name());
        JsonArray colors = new JsonArray();
        for (NamedColor c : p.colors()) {
            JsonObject co = new JsonObject();
            co.addProperty("n", c.name());
            co.addProperty("c", c.argb());
            colors.add(co);
        }
        o.add("colors", colors);
        return o;
    }

    static Palette decode(JsonObject o) {
        List<NamedColor> colors = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("colors")) {
            JsonObject c = e.getAsJsonObject();
            colors.add(new NamedColor(Codec.str(c, "n"), Codec.color(c, "c", -1)));
        }
        return new Palette(Codec.str(o, "n"), colors);
    }

    /** Built-in palettes first. */
    public List<Palette> all() {
        List<Palette> out = new ArrayList<>(BUILT_IN);
        out.addAll(own);
        return out;
    }

    public boolean builtIn(String name) {
        return BUILT_IN.stream().anyMatch(p -> p.name().equals(name));
    }

    public Palette find(String name) {
        for (Palette p : all()) if (p.name().equals(name)) return p;
        return null;
    }

    /** Adds a palette or replaces the user's palette of the same name. False for empty or built-in names. */
    public boolean add(Palette p) {
        if (p.name().isEmpty() || p.name().startsWith("@")) return false;
        int at = own.size();
        for (int i = 0; i < own.size(); i++) if (own.get(i).name().equals(p.name())) at = i;
        if (at == own.size()) own.add(p);
        else own.set(at, p);
        save();
        return true;
    }

    /** Changes the colours of one of the user's palettes. */
    public void replace(String name, Palette p) {
        if (!builtIn(name) && find(name) != null) add(p);
    }

    public boolean remove(String name) {
        if (!own.removeIf(p -> p.name().equals(name))) return false;
        save();
        return true;
    }

    public boolean rename(String from, String to) {
        String name = Text.line(to, Text.NAME);
        if (name.isEmpty() || name.startsWith("@") || find(name) != null) return false;
        for (int i = 0; i < own.size(); i++) {
            if (own.get(i).name().equals(from)) {
                own.set(i, new Palette(name, own.get(i).colors()));
                save();
                return true;
            }
        }
        return false;
    }

    private void save() {
        JsonObject o = new JsonObject();
        o.addProperty("schema", Codec.SCHEMA);
        JsonArray entries = new JsonArray();
        for (Palette p : own) entries.add(encode(p));
        o.add("palettes", entries);
        try {
            SafeFiles.writeJson(file, o);
        } catch (IOException e) {
            log.accept("Could not save palettes: " + e.getClass().getSimpleName());
        }
    }
}
