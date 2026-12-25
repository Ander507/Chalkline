package dev.ander507.chalkline.fabric;

import dev.ander507.chalkline.mc.LoaderInfo;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricLoader loader = FabricLoader.getInstance();
        String version = loader.getModContainer("chalkline").orElseThrow().getMetadata().getVersion().getFriendlyString();
        FabricHooks.register(new LoaderInfo("Fabric", loader.getConfigDir(), version));
    }
}
