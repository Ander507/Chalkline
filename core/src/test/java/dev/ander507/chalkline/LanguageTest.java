package dev.ander507.chalkline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.PointShape;
import dev.ander507.chalkline.model.RouteStyle;
import dev.ander507.chalkline.model.Symbol;
import dev.ander507.chalkline.model.Waypoint;
import dev.ander507.chalkline.store.Settings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every text the code asks for exists in both languages, with the same placeholders. */
class LanguageTest {
    private static final Path LANG = Path.of("../minecraft/src/main/resources/assets/chalkline/lang");
    private static final Pattern LITERAL = Pattern.compile("\"@?((?:chalkline|key)\\.[a-zA-Z0-9_.]*[a-zA-Z0-9_])\"");
    private static final Pattern SHORT = Pattern.compile("(?<![\\w.])(?:t\\(|link\\(f, )(?:[^\"();]*\\? )?\"([a-z0-9_.]*[a-z0-9_])\"(?: : \"([a-z0-9_.]*[a-z0-9_])\")?[,)]");
    /** Prefixes that code completes itself, and names that are not texts. */
    private static final Set<String> NOT_TEXTS = Set.of("chalkline.json", "chalkline.size", "chalkline.selftest", "chalkline.screenshots");

    private static JsonObject read(String language) throws IOException {
        return JsonParser.parseString(Files.readString(LANG.resolve(language + ".json"))).getAsJsonObject();
    }

    private static List<String> placeholders(String s) {
        List<String> found = new ArrayList<>();
        Matcher m = Pattern.compile("%(?:\\d+\\$)?[a-zA-Z%]").matcher(s);
        while (m.find()) found.add(m.group());
        return found;
    }

    private static String key(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    @Test
    void languagesMatch() throws IOException {
        JsonObject en = read("en_us"), da = read("da_dk");
        assertEquals(en.keySet(), da.keySet());
        for (String k : en.keySet()) {
            assertEquals(placeholders(en.get(k).getAsString()), placeholders(da.get(k).getAsString()), k);
            assertTrue(!en.get(k).getAsString().isBlank() && !da.get(k).getAsString().isBlank(), k);
        }
    }

    @Test
    void nothingIsMissing(@TempDir Path dir) throws IOException {
        Set<String> wanted = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String s = Files.readString(p);
                Matcher m = LITERAL.matcher(s);
                while (m.find()) wanted.add(m.group(1));
                m = SHORT.matcher(s);
                while (m.find()) for (int i = 1; i <= 2; i++) if (m.group(i) != null) wanted.add("chalkline.ui." + m.group(i));
            }
        }
        wanted.removeAll(NOT_TEXTS);
        for (Action a : Action.values()) wanted.add("key.chalkline." + key(a));
        for (MarkerType v : MarkerType.values()) wanted.add(v.key());
        for (Outline v : Outline.values()) wanted.add(v.key());
        for (PointShape v : PointShape.values()) wanted.add(v.key());
        for (RouteStyle v : RouteStyle.values()) wanted.add(v.key());
        for (Symbol v : Symbol.values()) wanted.add(v.key());
        for (Waypoint.Category v : Waypoint.Category.values()) wanted.add(v.key());
        for (Waypoint.Detail v : Waypoint.Detail.values()) wanted.add(v.key());
        for (Face v : Face.values()) wanted.add("chalkline.face." + key(v));
        for (Settings.Category v : Settings.Category.values()) wanted.add("chalkline.ui.settings." + key(v));
        for (Settings.Option<?> o : Settings.load(dir, s -> { }).all()) {
            wanted.add(o.translationKey());
            wanted.add(o.tooltipKey());
            if (o instanceof Settings.Choice<?> c) for (Enum<?> v : c.values()) wanted.add(o.translationKey() + "." + key(v));
        }
        wanted.removeAll(read("en_us").keySet());
        assertEquals(Set.of(), wanted);
    }
}
