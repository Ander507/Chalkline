package dev.ander507.chalkline.fabric;

import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.Gpu;
import dev.ander507.chalkline.mc.GuiCanvas;
import dev.ander507.chalkline.mc.Keys;
import dev.ander507.chalkline.mc.LoaderInfo;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** Everything that hangs on a Fabric API event. Those APIs change between Minecraft versions. */
final class FabricHooks {
    private FabricHooks() { }

    static void register(LoaderInfo info) {
        Keys keys = new Keys(KeyMapping.Category.register(Keys.categoryId()));
        keys.all().forEach(KeyMappingHelper::registerKeyMapping);
        ChalklineClient client = ChalklineClient.start(info, keys);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> client.tick());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> client.stop());
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            CameraRenderState camera = context.levelState().cameraRenderState;
            client.renderer().collect(camera.pos, camera.orientation, camera.projectionMatrix);
        });
        LevelRenderEvents.AFTER_SOLID_FEATURES.register(context -> client.renderer().draw(new Gpu.Target(context.renderPass())));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("chalkline", "hud"),
                graphics -> client.app().renderHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight()));
    }
}
