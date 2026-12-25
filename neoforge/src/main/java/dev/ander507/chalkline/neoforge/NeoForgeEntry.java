package dev.ander507.chalkline.neoforge;

import dev.ander507.chalkline.mc.LoaderInfo;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;

/** Client only: on a dedicated server this class is never constructed. */
@Mod(value = "chalkline", dist = Dist.CLIENT)
public final class NeoForgeEntry {
    public NeoForgeEntry(IEventBus modBus, ModContainer container) {
        NeoForgeHooks.register(modBus, container,
                new LoaderInfo("NeoForge", FMLPaths.CONFIGDIR.get(), container.getModInfo().getVersion().toString()));
    }
}
