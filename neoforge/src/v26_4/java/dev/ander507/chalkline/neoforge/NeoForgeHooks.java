package dev.ander507.chalkline.neoforge;

import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.GuiCanvas;
import dev.ander507.chalkline.mc.Keys;
import dev.ander507.chalkline.mc.LoaderInfo;
import dev.ander507.chalkline.mc.WorldRenderer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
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
            event.registerStaticPipeline(WorldRenderer.MARKS, RenderPassLayouts.COLOR_DEPTH);
            event.registerStaticPipeline(WorldRenderer.LABELS, RenderPassLayouts.COLOR_DEPTH);
        });
        modBus.addListener(RegisterHudLayersEvent.class, event -> event.registerAboveAll(Identifier.fromNamespaceAndPath("chalkline", "hud"),
                graphics -> client.app().renderHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight())));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> client.platform().menuScreen(parent));

        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> client.tick());
        NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent.class, event -> client.stop());
        NeoForge.EVENT_BUS.addListener(SubmitCustomGeometryEvent.class, event -> client.renderer()
                .collect(event.getLevelRenderState().cameraRenderState, event.getPoseStack(), event.getSubmitNodeCollector()));
        // Solid terrain and entities are drawn, translucent terrain is not yet
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.AfterOpaqueFeatures.class, event -> client.renderer().draw(event.getRenderPass()));
    }
}
