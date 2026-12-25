package dev.ander507.chalkline.selftest;

import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/** Runs a {@link Scenario} with Fabric's client game test API: {@code gradlew :fabric:runClientGameTest}. */
public final class FabricSelfTest implements FabricClientGameTest {
    private static final int[] SIZE = java.util.Arrays.stream(System.getProperty("chalkline.size", "854x480").split("x")).mapToInt(Integer::parseInt).toArray();

    @Override
    public void runTest(ClientGameTestContext context) {
        Path out = Path.of(System.getProperty("chalkline.screenshots", "screenshots"));
        Scenario scenario = Scenario.byName(System.getProperty("chalkline.selftest", "scene"));
        try (TestSingleplayerContext world = (scenario.terrain() ? context.worldBuilder().setUseConsistentSettings(false).adjustSettings(w -> w.setSeed(Scenario.SEED)) : context.worldBuilder()).create()) {
            world.getConnection().waitForChunksRender();
            for (Scenario.Step step : scenario.steps()) {
                context.runOnClient(step.action()::accept);
                context.waitTicks(step.ticks());
                if (step.screenshot() != null) {
                    context.takeScreenshot(TestScreenshotOptions.of(step.screenshot()).withDestinationDir(out).withSize(SIZE[0], SIZE[1]).disableCounterPrefix());
                }
            }
        }
    }
}
