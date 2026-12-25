package dev.ander507.chalkline.store;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

/** All settings. Each option is declared once and drives both the file and the settings screen. */
public final class Settings {
    public enum Category { GENERAL, RENDERING, WAYPOINTS, INTERFACE, ACCESSIBILITY, PRIVACY }

    public enum PointSnap {
        OFF(0), HALF(2), QUARTER(4), EIGHTH(8), SIXTEENTH(16);

        /** Snap positions per block, 0 for free placement. */
        public final int steps;

        PointSnap(int steps) {
            this.steps = steps;
        }
    }

    /** CUSTOM follows the four switches below it. */
    public enum WaypointLabel { COMPACT, STANDARD, DETAILED, CUSTOM }

    public enum InterfaceSize { SMALLER, NORMAL, LARGER }

    public enum ToolHud { OFF, ON_CHANGE, ALWAYS }

    public enum Corner { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

    public abstract static class Option<T> {
        public final String key;
        public final Category category;
        public final T defaultValue;
        private T value;

        Option(String key, Category category, T defaultValue) {
            this.key = key;
            this.category = category;
            this.defaultValue = defaultValue;
            value = defaultValue;
        }

        public T get() {
            return value;
        }

        public void set(T v) {
            value = clamp(Objects.requireNonNull(v));
        }

        public void reset() {
            value = defaultValue;
        }

        public boolean isDefault() {
            return value.equals(defaultValue);
        }

        public String translationKey() {
            return "chalkline.option." + key;
        }

        public String tooltipKey() {
            return translationKey() + ".tooltip";
        }

        T clamp(T v) {
            return v;
        }

        abstract JsonElement write();

        /** Leaves the value alone when the JSON does not fit. */
        abstract void read(JsonElement e);
    }

    public static final class Bool extends Option<Boolean> {
        Bool(String key, Category category, boolean def) {
            super(key, category, def);
        }

        @Override
        JsonElement write() {
            return new JsonPrimitive(get());
        }

        @Override
        void read(JsonElement e) {
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) set(e.getAsBoolean());
        }
    }

    public static final class Int extends Option<Integer> {
        public final int min, max, step;

        Int(String key, Category category, int def, int min, int max, int step) {
            super(key, category, def);
            this.min = min;
            this.max = max;
            this.step = step;
        }

        @Override
        Integer clamp(Integer v) {
            int c = Math.max(min, Math.min(max, v));
            return Math.min(max, min + Math.round((c - min) / (float) step) * step);
        }

        @Override
        JsonElement write() {
            return new JsonPrimitive(get());
        }

        @Override
        void read(JsonElement e) {
            set((int) Math.max(min, Math.min(max, Codec.finite(e))));
        }
    }

    public static final class Dbl extends Option<Double> {
        public final double min, max, step;

        Dbl(String key, Category category, double def, double min, double max, double step) {
            super(key, category, def);
            this.min = min;
            this.max = max;
            this.step = step;
        }

        @Override
        Double clamp(Double v) {
            double c = Double.isFinite(v) ? Math.max(min, Math.min(max, v)) : defaultValue;
            double snapped = min + Math.round((c - min) / step) * step;
            return Math.min(max, Math.round(snapped * 1e6) / 1e6); // Without this 0.1 steps drift and never equal the default
        }

        @Override
        JsonElement write() {
            return new JsonPrimitive(get());
        }

        @Override
        void read(JsonElement e) {
            set(Codec.finite(e));
        }
    }

    public static final class Choice<E extends Enum<E>> extends Option<E> {
        Choice(String key, Category category, E def) {
            super(key, category, def);
        }

        public List<E> values() {
            return List.of(defaultValue.getDeclaringClass().getEnumConstants());
        }

        @Override
        JsonElement write() {
            return new JsonPrimitive(get().name());
        }

        @Override
        void read(JsonElement e) {
            for (E v : values()) if (v.name().equals(e.getAsString())) set(v);
        }
    }

    private final List<Option<?>> options = new ArrayList<>();

    public final Bool enabled = bool("enabled", Category.GENERAL, true);
    public final Int reach = integer("reach", Category.GENERAL, 20, 5, 64, 1);
    public final Int autosaveSeconds = integer("autosaveSeconds", Category.GENERAL, 3, 1, 60, 1);
    public final Int undoSteps = integer("undoSteps", Category.GENERAL, 100, 10, 1000, 10);
    public final Bool confirmBulkDelete = bool("confirmBulkDelete", Category.GENERAL, true);
    public final Int bulkDeleteThreshold = integer("bulkDeleteThreshold", Category.GENERAL, 10, 2, 100, 1);
    public final Choice<PointSnap> pointSnap = choice("pointSnap", Category.GENERAL, PointSnap.OFF);
    public final Bool autoNumber = bool("autoNumber", Category.GENERAL, true);
    public final Bool switchProfileWarning = bool("switchProfileWarning", Category.GENERAL, true);

    public final Int renderDistance = integer("renderDistance", Category.RENDERING, 96, 16, 256, 8);
    public final Dbl lineWidth = decimal("lineWidth", Category.RENDERING, 1, 0.5, 3, 0.25);
    public final Dbl fillOpacity = decimal("fillOpacity", Category.RENDERING, 1, 0.1, 2, 0.1);
    public final Bool contrastBorder = bool("contrastBorder", Category.RENDERING, true);
    /** Size of symbols and numbers, as a share of the block face. */
    public final Dbl symbolSize = decimal("symbolSize", Category.RENDERING, 0.42, 0.24, 0.7, 0.02);
    /** How far away symbols stay readable before they fade, as a factor. Lines and labels have their own ranges. */
    public final Dbl symbolRange = decimal("symbolRange", Category.RENDERING, 1, 0.25, 3, 0.25);
    /** Faint lines between the blocks of a joined shape. */
    public final Bool blockGrid = bool("blockGrid", Category.RENDERING, false);
    /** Neighbouring blocks with the same mark are drawn as one shape. */
    public final Bool joinMarks = bool("joinMarks", Category.RENDERING, true);
    public final Dbl fadeStart = decimal("fadeStart", Category.RENDERING, 0.75, 0.2, 1, 0.05);
    public final Bool labels = bool("labels", Category.RENDERING, true);
    public final Int labelDistance = integer("labelDistance", Category.RENDERING, 32, 4, 96, 4);
    public final Dbl labelScale = decimal("labelScale", Category.RENDERING, 1, 0.5, 2.5, 0.25);
    public final Bool labelsOnlyLookedAt = bool("labelsOnlyLookedAt", Category.RENDERING, false);

    /** Off removes every waypoint feature from play, for servers that do not allow it. Saved waypoints stay saved. */
    public final Bool waypoints = bool("waypoints", Category.WAYPOINTS, true);
    public final Choice<WaypointLabel> waypointLabel = choice("waypointLabel", Category.WAYPOINTS, WaypointLabel.STANDARD);
    public final Bool waypointIcon = bool("waypointIcon", Category.WAYPOINTS, true);
    public final Bool waypointName = bool("waypointName", Category.WAYPOINTS, true);
    public final Bool waypointDistance = bool("waypointDistance", Category.WAYPOINTS, true);
    public final Bool waypointCoordinates = bool("waypointCoordinates", Category.WAYPOINTS, false);
    public final Int waypointRange = integer("waypointRange", Category.WAYPOINTS, 512, 64, 8192, 64);
    public final Int waypointLimit = integer("waypointLimit", Category.WAYPOINTS, 24, 1, 64, 1);
    public final Dbl waypointScale = decimal("waypointScale", Category.WAYPOINTS, 1, 0.5, 2.5, 0.25);
    public final Dbl waypointBackground = decimal("waypointBackground", Category.WAYPOINTS, 0.6, 0, 1, 0.05);
    public final Bool waypointShadow = bool("waypointShadow", Category.WAYPOINTS, false);
    public final Dbl waypointFade = decimal("waypointFade", Category.WAYPOINTS, 0.8, 0.2, 1, 0.05);

    public final Int wheelSize = integer("wheelSize", Category.INTERFACE, 84, 60, 120, 4);
    public final Int wheelSlots = integer("wheelSlots", Category.INTERFACE, 10, 4, 12, 1);
    public final Choice<InterfaceSize> interfaceSize = choice("interfaceSize", Category.INTERFACE, InterfaceSize.NORMAL);
    public final Bool tooltips = bool("tooltips", Category.INTERFACE, true);
    public final Bool sounds = bool("sounds", Category.INTERFACE, true);
    public final Choice<ToolHud> toolHud = choice("toolHud", Category.INTERFACE, ToolHud.ON_CHANGE);
    public final Choice<Corner> sequenceHudCorner = choice("sequenceHudCorner", Category.INTERFACE, Corner.TOP_LEFT);
    public final Choice<Corner> stopwatchHudCorner = choice("stopwatchHudCorner", Category.INTERFACE, Corner.TOP_RIGHT);
    public final Int hudOffsetX = integer("hudOffsetX", Category.INTERFACE, 4, 0, 200, 1);
    public final Int hudOffsetY = integer("hudOffsetY", Category.INTERFACE, 4, 0, 200, 1);
    public final Bool showPrecision = bool("showPrecision", Category.INTERFACE, false);

    public final Bool reducedMotion = bool("reducedMotion", Category.ACCESSIBILITY, false);
    public final Bool highContrast = bool("highContrast", Category.ACCESSIBILITY, false);
    /** List rows and the wheel show a shape next to every colour. */
    public final Bool shapeHints = bool("shapeHints", Category.ACCESSIBILITY, true);

    public final Bool exportCoordinatesWarning = bool("exportCoordinatesWarning", Category.PRIVACY, true);
    public final Bool relativeExportDefault = bool("relativeExportDefault", Category.PRIVACY, true);
    public final Bool hideCoordinates = bool("hideCoordinates", Category.PRIVACY, false);

    public UUID activePreset;
    public boolean onboardingDone;
    public int[] favouriteColors = new int[0];
    public int[] recentColors = new int[0];

    private final Path file;
    private final Consumer<String> log;

    private Settings(Path file, Consumer<String> log) {
        this.file = file;
        this.log = log;
    }

    public List<Option<?>> all() {
        return Collections.unmodifiableList(options);
    }

    public static Settings load(Path root, Consumer<String> log) {
        Settings s = new Settings(root.resolve("settings.json"), log);
        JsonObject o = SafeFiles.readConfig(s.file, log);
        if (o == null) return s;
        if (o.get("options") instanceof JsonObject values) {
            for (Option<?> option : s.options) {
                JsonElement e = values.get(option.key);
                if (e == null) continue;
                try {
                    option.read(e);
                } catch (RuntimeException bad) {
                    log.accept("Ignored a bad value for " + option.key);
                }
            }
        }
        s.activePreset = Codec.idOrNull(Codec.str(o, "activePreset"));
        s.onboardingDone = Codec.bool(o, "onboardingDone", false);
        s.favouriteColors = colors(o.get("favouriteColors"));
        s.recentColors = colors(o.get("recentColors"));
        return s;
    }

    public void save() {
        JsonObject o = new JsonObject();
        o.addProperty("schema", Codec.SCHEMA);
        JsonObject values = new JsonObject();
        for (Option<?> option : options) if (!option.isDefault()) values.add(option.key, option.write());
        o.add("options", values);
        if (activePreset != null) o.addProperty("activePreset", activePreset.toString());
        o.addProperty("onboardingDone", onboardingDone);
        o.add("favouriteColors", array(favouriteColors));
        o.add("recentColors", array(recentColors));
        try {
            SafeFiles.writeJson(file, o);
        } catch (IOException e) {
            log.accept("Could not save settings: " + e.getClass().getSimpleName());
        }
    }

    private static JsonArray array(int[] values) {
        JsonArray a = new JsonArray();
        for (int v : values) a.add(v);
        return a;
    }

    private static int[] colors(JsonElement e) {
        if (!(e instanceof JsonArray a)) return new int[0];
        return a.asList().stream()
                .filter(v -> v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber())
                .mapToInt(v -> (int) v.getAsDouble())
                .limit(64)
                .toArray();
    }

    private <O extends Option<?>> O register(O option) {
        options.add(option);
        return option;
    }

    private Bool bool(String key, Category c, boolean def) {
        return register(new Bool(key, c, def));
    }

    private Int integer(String key, Category c, int def, int min, int max, int step) {
        return register(new Int(key, c, def, min, max, step));
    }

    private Dbl decimal(String key, Category c, double def, double min, double max, double step) {
        return register(new Dbl(key, c, def, min, max, step));
    }

    private <E extends Enum<E>> Choice<E> choice(String key, Category c, E def) {
        return register(new Choice<>(key, c, def));
    }
}
