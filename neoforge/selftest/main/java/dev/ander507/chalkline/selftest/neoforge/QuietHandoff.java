package dev.ander507.chalkline.selftest.neoforge;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** From 26.3 on NeoForge shows the window itself. Older versions do not have this class. */
@Pseudo
@Mixin(targets = "net.neoforged.neoforge.client.loading.earlydisplay.EarlyWindowHandoff", remap = false)
abstract class QuietHandoff {
    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_ShowWindow(J)Z", remap = false), require = 0, remap = false)
    private static boolean chalkline$stayHidden(long window) {
        return true;
    }
}
