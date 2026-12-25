package dev.ander507.chalkline.store;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigTest {
    @TempDir Path root;

    private boolean hasFile(String prefix) throws IOException {
        try (Stream<Path> s = Files.list(root)) {
            return s.anyMatch(p -> p.getFileName().toString().startsWith(prefix));
        }
    }

    @Test
    void settingsPersistClampAndRecover() throws IOException {
        Settings s = Settings.load(root, m -> { });
        s.reach.set(1000);
        s.undoSteps.set(104);
        s.fillOpacity.set(1.7);
        s.interfaceSize.set(Settings.InterfaceSize.LARGER);
        s.enabled.set(false);
        s.onboardingDone = true;
        s.activePreset = UUID.randomUUID();
        s.recentColors = new int[]{-1, 0xFF00FF00};
        s.save();
        Settings back = Settings.load(root, m -> { });
        assertEquals(64, back.reach.get());
        assertEquals(100, back.undoSteps.get());
        assertEquals(1.7, back.fillOpacity.get());
        assertEquals(Settings.InterfaceSize.LARGER, back.interfaceSize.get());
        assertFalse(back.enabled.get());
        assertTrue(back.onboardingDone);
        assertEquals(s.activePreset, back.activePreset);
        assertArrayEquals(s.recentColors, back.recentColors);
        back.fillOpacity.set(1.0);
        assertTrue(back.fillOpacity.isDefault());

        Files.writeString(root.resolve("settings.json"), "{\"schema\":1,\"options\":{\"reach\":\"far\",\"wheelSlots\":6}}");
        Settings partial = Settings.load(root, m -> { });
        assertEquals(20, partial.reach.get());
        assertEquals(6, partial.wheelSlots.get());

        Files.writeString(root.resolve("settings.json"), "{broken");
        assertTrue(Settings.load(root, m -> { }).enabled.get());
        assertTrue(hasFile("settings.corrupt-"));
    }

    @Test
    void presetsKeepOrderWheelAndSurviveCorruption() throws IOException {
        Presets p = new Presets(root, m -> { });
        assertEquals(10, p.all().size());
        assertEquals(10, p.wheel().size());
        UUID danger = p.all().get(0).id();
        assertEquals(danger, new Presets(root.resolve("other"), m -> { }).all().get(0).id(), "built-in ids are fixed");
        p.add(p.all().get(0).withName("Mine").withId(UUID.randomUUID()));
        p.move(danger, 5);
        p.remove(p.all().get(0).id());
        Presets back = new Presets(root, m -> { });
        assertEquals(p.all(), back.all());
        assertEquals(p.wheel(), back.wheel());
        back.resetDefaults();
        assertEquals(11, back.all().size());
        assertEquals("Mine", back.all().get(10).name());
        assertEquals(danger, back.wheel().get(0));

        Files.writeString(root.resolve("presets.json"), "nonsense");
        assertEquals(10, new Presets(root, m -> { }).all().size());
        assertTrue(hasFile("presets.corrupt-"));
    }

    @Test
    void palettesPersistAndTravel() throws Exception {
        Palettes p = new Palettes(root, m -> { });
        Palettes.Palette mine = new Palettes.Palette("Mine", List.of(new Palettes.NamedColor("sky", 0xFF00AAFF)));
        assertTrue(p.add(mine));
        assertTrue(p.rename("Mine", "Ours"));
        assertFalse(p.remove("@chalkline.palette.default"));
        Palettes back = new Palettes(root, m -> { });
        assertEquals(5, back.all().size());
        assertEquals(mine.colors(), back.find("Ours").colors());

        Presets presets = new Presets(root, m -> { });
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Exchange.write(out, new Exchange.Content(List.of(), List.of(), List.of(), List.of(), List.of(), presets.all(), List.of(mine), List.of()),
                new Exchange.ExportOptions(true, 0, 0, 0, false, false));
        Exchange.Preview read = Exchange.read(new java.io.ByteArrayInputStream(out.toByteArray()), out.size());
        assertEquals(presets.all(), read.content().presets());
        assertEquals(List.of(mine), read.content().palettes());

        Files.writeString(root.resolve("palettes.json"), "{");
        assertEquals(4, new Palettes(root, m -> { }).all().size());
        assertTrue(hasFile("palettes.corrupt-"));
    }
}
