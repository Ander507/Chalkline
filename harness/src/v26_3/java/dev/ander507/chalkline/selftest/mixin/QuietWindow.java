package dev.ander507.chalkline.selftest.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The window is made hidden and stays so: it covers nothing and takes no focus. Pictures come from the game's own buffer. */
@Mixin(Window.class)
abstract class QuietWindow {
    private static final long SDL_WINDOW_HIDDEN = 8;

    @ModifyArg(method = "createWindow", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuBackend;createWindow(Ljava/lang/String;IIJ)J"), index = 3)
    private long chalkline$hidden(long flags) {
        return flags | SDL_WINDOW_HIDDEN;
    }
}
