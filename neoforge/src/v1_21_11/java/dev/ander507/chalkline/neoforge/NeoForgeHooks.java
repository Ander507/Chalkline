package dev.ander507.chalkline.neoforge;

import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.Gpu;
import dev.ander507.chalkline.mc.GuiCanvas;
import dev.ander507.chalkline.mc.Keys;
import dev.ander507.chalkline.mc.LoaderInfo;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

/** Everything that hangs on a NeoForge event. Those APIs change between Minecraft versions. */
final class NeoForgeHooks {
    private NeoForgeHooks() { }

    static void register(IEventBus modBus, ModContainer container, LoaderInfo info) {
        KeyMapping.Category category = new KeyMapping.Category(Keys.categoryId());
        Keys keys = new Keys(category);
        ChalklineClient client = ChalklineClient.start(info, keys);

        modBus.addListener(RegisterKeyMappingsEvent.class, event -> {
            event.registerCategory(category);
            keys.all().forEach(event::register);
        });
        modBus.addListener(RegisterRenderPipelinesEvent.class, event -> {
            event.registerPipeline(Gpu.MARKS);
            event.registerPipeline(Gpu.LABELS);
        });
        modBus.addListener(RegisterGuiLayersEvent.class, event -> event.registerAboveAll(Identifier.fromNamespaceAndPath("chalkline", "hud"),
                (graphics, delta) -> client.app().renderHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight())));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> client.platform().menuScreen(parent));

        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> client.tick());
        NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, event -> client.stop());
        // The field of view as it is drawn, including sprinting and spyglasses; the hand has its own
        float[] fov = {70};
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ViewportEvent.ComputeFov.class, event -> {
            if (event.usedConfiguredFov()) fov[0] = event.getFOV();
        });
        // Solid terrain, entities and block entities are drawn, translucent terrain is not yet
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.AfterEntities.class, event -> {
            CameraRenderState camera = event.getLevelRenderState().cameraRenderState;
            client.renderer().collect(camera.pos, camera.orientation, Minecraft.getInstance().gameRenderer.getProjectionMatrix(fov[0]));
            client.renderer().draw(new Gpu.Target());
        });
    }
}
