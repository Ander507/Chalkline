package dev.ander507.chalkline.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.ander507.chalkline.mc.ChalklineClient;

/** Only loaded by Mod Menu, so the mod works without it. */
public final class ModMenuEntry implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> ChalklineClient.get().platform().menuScreen(parent);
    }
}
