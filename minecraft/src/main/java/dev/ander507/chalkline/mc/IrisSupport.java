package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import org.slf4j.LoggerFactory;

/**
 * Shader packs replace Minecraft's programs, and Iris needs to be told which one stands in for a mod's pipeline.
 * Reflection, so that Iris stays entirely optional.
 */
final class IrisSupport {
    private IrisSupport() { }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void assign(RenderPipeline... pipelines) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Class<?> program = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
            Object iris = api.getMethod("getInstance").invoke(null);
            Object basic = Enum.valueOf((Class<? extends Enum>) program, "BASIC");
            for (RenderPipeline pipeline : pipelines) {
                api.getMethod("assignPipeline", RenderPipeline.class, program).invoke(iris, pipeline, basic);
            }
        } catch (ClassNotFoundException absent) {
            // No Iris
        } catch (ReflectiveOperationException | RuntimeException e) {
            LoggerFactory.getLogger("Chalkline").warn("Could not register with Iris; marks may look wrong with shader packs", e);
        }
    }
}
