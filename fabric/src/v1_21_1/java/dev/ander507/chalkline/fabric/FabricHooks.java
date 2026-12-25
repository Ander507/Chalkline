package dev.ander507.chalkline.fabric;

import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.Gpu;
import dev.ander507.chalkline.mc.GuiCanvas;
import dev.ander507.chalkline.mc.Keys;
import dev.ander507.chalkline.mc.LoaderInfo;
import dev.ander507.chalkline.mc.Programs;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

/** Everything that hangs on a Fabric API event. Those APIs change between Minecraft versions. */
final class FabricHooks {
    private FabricHooks() { }

    static void register(LoaderInfo info) {
        Keys keys = new Keys(Keys.CATEGORY);
        keys.all().forEach(KeyBindingHelper::registerKeyBinding);
        ChalklineClient client = ChalklineClient.start(info, keys);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> client.tick());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> client.stop());
        HudRenderCallback.EVENT.register((graphics, delta) ->
                client.app().renderHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight()));
        CoreShaderRegistrationCallback.EVENT.register(context -> {
            context.register(Programs.MARK, Programs.FORMAT, Programs::setMarks);
            context.register(Programs.LABEL, Programs.FORMAT, Programs::setLabels);
        });
        // Solid terrain, entities, chests and block cracks are drawn, water and glass are not yet
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> {
            client.renderer().collect(context.camera().getPosition(), context.camera().rotation(), context.projectionMatrix());
            client.renderer().draw(new Gpu.Target());
        });
    }
}
