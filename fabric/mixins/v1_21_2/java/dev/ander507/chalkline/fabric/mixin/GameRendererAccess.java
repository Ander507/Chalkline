package dev.ander507.chalkline.fabric.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The field of view as it is drawn, including sprinting and spyglasses. */
@Mixin(GameRenderer.class)
interface GameRendererAccess {
    @Invoker("getFov")
    float chalkline$fov(Camera camera, float partialTick, boolean useSetting);
}
