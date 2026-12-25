package dev.ander507.chalkline.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.Gpu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric API has no world render events in 1.21.9 and different ones in 1.21.10 and 1.21.11. Block cracks are drawn right
 * where Chalkline belongs in all three: solid terrain and entities are done, water and glass are not.
 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Inject(method = "renderBlockDestroyAnimation", at = @At("HEAD"))
    private void chalkline$draw(PoseStack pose, MultiBufferSource.BufferSource buffers, LevelRenderState state, CallbackInfo info) {
        ChalklineClient client = ChalklineClient.get();
        if (client == null) return;
        Minecraft mc = Minecraft.getInstance();
        GameRenderer game = mc.gameRenderer;
        CameraRenderState camera = state.cameraRenderState;
        float fov = ((GameRendererAccess) game).chalkline$fov(game.getMainCamera(), mc.getDeltaTracker().getGameTimeDeltaPartialTick(true), true);
        client.renderer().collect(camera.pos, camera.orientation, game.getProjectionMatrix(fov));
        client.renderer().draw(new Gpu.Target());
    }
}
