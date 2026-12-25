package dev.ander507.chalkline.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.Gpu;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Block cracks are drawn right where Chalkline belongs: solid terrain, entities and chests are done, water and glass are not. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Inject(method = "renderBlockDestroyAnimation", at = @At("HEAD"))
    private void chalkline$draw(PoseStack pose, Camera camera, MultiBufferSource.BufferSource buffers, CallbackInfo info) {
        ChalklineClient client = ChalklineClient.get();
        if (client == null) return;
        Minecraft mc = Minecraft.getInstance();
        GameRenderer game = mc.gameRenderer;
        float fov = ((GameRendererAccess) game).chalkline$fov(camera, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true), true);
        client.renderer().collect(camera.getPosition(), camera.rotation(), game.getProjectionMatrix(fov));
        client.renderer().draw(new Gpu.Target());
    }
}
