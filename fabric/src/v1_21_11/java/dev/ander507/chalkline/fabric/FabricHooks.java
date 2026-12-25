package dev.ander507.chalkline.fabric;

import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.GuiCanvas;
import dev.ander507.chalkline.mc.Keys;
import dev.ander507.chalkline.mc.LoaderInfo;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Everything that hangs on a Fabric API event. Those APIs change between Minecraft versions. */
final class FabricHooks {
    private FabricHooks() { }

    static void register(LoaderInfo info) {
        Keys keys = new Keys(KeyMapping.Category.register(Keys.categoryId()));
        keys.all().forEach(KeyBindingHelper::registerKeyBinding);
        ChalklineClient client = ChalklineClient.start(info, keys);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> client.tick());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> client.stop());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("chalkline", "hud"),
                (graphics, delta) -> client.app().renderHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight()));
    }
}
