package dev.ander507.chalkline.neoforge;

import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.Gpu;
import dev.ander507.chalkline.mc.GuiCanvas;
import dev.ander507.chalkline.mc.Keys;
import dev.ander507.chalkline.mc.LoaderInfo;
import dev.ander507.chalkline.mc.Programs;
import java.io.IOException;
import java.io.UncheckedIOException;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

/** Everything that hangs on a NeoForge event. Those APIs change between Minecraft versions. */
final class NeoForgeHooks {
    private NeoForgeHooks() { }

    static void register(IEventBus modBus, ModContainer container, LoaderInfo info) {
        Keys keys = new Keys(Keys.CATEGORY);
        ChalklineClient client = ChalklineClient.start(info, keys);

        modBus.addListener(RegisterKeyMappingsEvent.class, event -> keys.all().forEach(event::register));
        modBus.addListener(RegisterShadersEvent.class, event -> {
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(), Programs.MARK, Programs.FORMAT), Programs::setMarks);
                event.registerShader(new ShaderInstance(event.getResourceProvider(), Programs.LABEL, Programs.FORMAT), Programs::setLabels);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        modBus.addListener(RegisterGuiLayersEvent.class, event -> event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("chalkline", "hud"),
                (graphics, delta) -> client.app().renderHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight())));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> client.platform().menuScreen(parent));

        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> client.tick());
        NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, event -> client.stop());
        // The field of view as it is drawn, including sprinting and spyglasses; the hand has its own
        double[] fov = {70};
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ViewportEvent.ComputeFov.class, event -> {
            if (event.usedConfiguredFov()) fov[0] = event.getFOV();
        });
        // Solid terrain, entities and block entities are drawn, translucent terrain is not yet
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, event -> {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
            Camera camera = event.getCamera();
            client.renderer().collect(camera.getPosition(), camera.rotation(), Minecraft.getInstance().gameRenderer.getProjectionMatrix(fov[0]));
            client.renderer().draw(new Gpu.Target());
        });
    }
}
