package dev.ander507.chalkline.selftest.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** The window is made hidden and stays so: it covers nothing and takes no focus. Pictures come from the game's own buffer. */
@Mixin(Window.class)
abstract class QuietWindow {
    @Redirect(method = "show", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_ShowWindow(J)Z", remap = false))
    private boolean chalkline$stayHidden(long window) {
        return true;
    }
}
