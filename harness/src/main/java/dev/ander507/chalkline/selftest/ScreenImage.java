package dev.ander507.chalkline.selftest;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** The picture the game has drawn. */
final class ScreenImage {
    private ScreenImage() { }

    static void take(Minecraft mc, Consumer<NativeImage> then) {
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), then);
    }
}
