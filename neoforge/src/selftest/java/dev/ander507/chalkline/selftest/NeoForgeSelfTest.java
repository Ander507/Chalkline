package dev.ander507.chalkline.selftest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development only, started with {@code gradlew :neoforge:runSelftest}: creates a flat world from the title screen, runs
 * the scenario named by {@code chalkline.selftest} tick by tick, saves screenshots and quits.
 */
@Mod(value = "chalkline_selftest", dist = Dist.CLIENT)
public final class NeoForgeSelfTest {
    private static final Logger LOG = LoggerFactory.getLogger("Chalkline selftest");
    private static final String WORLD = "chalkline-selftest";

    private final String name = System.getProperty("chalkline.selftest");
    private List<Scenario.Step> steps;
    private int next;
    private int wait = 40;
    private boolean created;
    private boolean done;

    public NeoForgeSelfTest() {
        if (name != null) NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick(Minecraft.getInstance()));
    }

    private void tick(Minecraft mc) {
        if (done) return;
        mc.options.pauseOnLostFocus = false;
        try {
            if (!created) {
                // Whatever sits there once loading is over (title, loading warnings, first-launch screens) is replaced
                if (mc.gui.overlay() == null && mc.gui.screen() != null && --wait <= 0) create(mc);
                return;
            }
            if (mc.level == null || mc.player == null) return;
            if (steps == null) {
                steps = Scenario.byName(name).steps();
                wait = 100; // Let the chunks arrive and render
                return;
            }
            if (--wait > 0) return;
            if (next > 0) {
                String shot = steps.get(next - 1).screenshot();
                if (shot != null) screenshot(mc, shot);
            }
            if (next == steps.size()) {
                finish(mc, "passed");
                return;
            }
            Scenario.Step step = steps.get(next++);
            step.action().accept(mc);
            wait = Math.max(1, step.ticks());
        } catch (Throwable t) {
            LOG.error("Self test failed", t);
            finish(mc, "FAILED");
        }
    }

    private void create(Minecraft mc) throws IOException {
        created = true;
        Path old = mc.getLevelSource().getBaseDir().resolve(WORLD);
        if (Files.exists(old)) {
            try (Stream<Path> files = Files.walk(old)) {
                for (Path p : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
        boolean terrain = Scenario.byName(name).terrain();
        LevelSettings settings = new LevelSettings(WORLD, GameType.SPECTATOR,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, terrain ? new WorldOptions(WorldOptions.parseSeed(Scenario.SEED).orElseThrow(), true, false) : new WorldOptions(1, false, false),
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(terrain ? WorldPresets.NORMAL : WorldPresets.FLAT).value().createWorldDimensions(),
                new TitleScreen());
    }

    private static void screenshot(Minecraft mc, String name) {
        Path dir = Path.of(System.getProperty("chalkline.screenshots", "screenshots"));
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                Files.createDirectories(dir);
                image.writeToFile(dir.resolve(name + ".png"));
                LOG.info("screenshot {}", name);
            } catch (IOException e) {
                LOG.error("Could not save " + name, e);
            }
        });
    }

    private void finish(Minecraft mc, String result) {
        done = true;
        LOG.info("Self test {}", result);
        mc.stop();
    }
}
