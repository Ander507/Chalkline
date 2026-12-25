package dev.ander507.chalkline.selftest.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 26.2 shows its window in a step of its own. */
@Mixin(Minecraft.class)
abstract class QuietShow {
    @Redirect(method = "*", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwShowWindow(J)V", remap = false))
    private static void chalkline$stayHidden(long window) { }
}
