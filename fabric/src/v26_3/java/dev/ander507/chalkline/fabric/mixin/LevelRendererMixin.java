package dev.ander507.chalkline.fabric.mixin;

import com.mojang.renderpearl.api.commands.RenderPass;
import dev.ander507.chalkline.mc.ChalklineClient;
import dev.ander507.chalkline.mc.Gpu;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric API's event at this point does not hand out the open render pass in 26.3. */
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    @Inject(method = "executeSolid", at = @At("TAIL"))
    private void chalkline$draw(ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, CallbackInfo info) {
        ChalklineClient client = ChalklineClient.get();
        if (client != null) client.renderer().draw(new Gpu.Target(pass));
    }
}
