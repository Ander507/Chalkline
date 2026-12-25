package dev.ander507.chalkline.selftest.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tests feed their input to the game directly and must never touch the mouse of whoever is at the computer. */
@Mixin(InputConstants.class)
abstract class QuietMouse {
    @Inject(method = {"grabMouse", "releaseMouse"}, at = @At("HEAD"), cancellable = true)
    private static void chalkline$leaveTheMouseAlone(CallbackInfo info) {
        info.cancel();
    }
}
