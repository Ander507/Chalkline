package dev.ander507.chalkline.selftest;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

/** A visual test as data, so that both loaders can drive it: each loader only knows how to wait and take pictures. */
public interface Scenario {
    /**
     * @param action     run on the client thread
     * @param ticks      to wait afterwards
     * @param screenshot name of the picture to take after waiting, or null
     */
    record Step(Consumer<Minecraft> action, int ticks, String screenshot) { }

    List<Step> steps();

    static Scenario byName(String name) {
        return switch (name) {
            case "scene" -> new SceneScenario();
            case "marks" -> new MarksScenario("compare");
            case "places" -> new MarksScenario("places");
            case "motion" -> new MarksScenario("motion");
            case "bench" -> new MarksScenario("bench");
            default -> throw new IllegalArgumentException("Unknown scenario " + name);
        };
    }
}
