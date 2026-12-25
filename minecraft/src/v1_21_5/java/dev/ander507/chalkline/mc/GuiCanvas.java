package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ander507.chalkline.ui.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector3f;

/** {@link Canvas} over Minecraft's GUI drawing. Without graphics it can only measure. */
public final class GuiCanvas implements Canvas {
    private final GuiGraphics graphics;
    private final Font font = Minecraft.getInstance().font;

    public GuiCanvas(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    /** Plain characters in the default style: nothing in the string is interpreted. */
    private static FormattedCharSequence plain(String s) {
        return FormattedCharSequence.forward(s, Style.EMPTY);
    }

    @Override
    public void fill(int x0, int y0, int x1, int y1, int argb) {
        if (graphics != null) graphics.fill(x0, y0, x1, y1, argb);
    }

    @Override
    public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
        if (graphics != null) graphics.fillGradient(x0, y0, x1, y1, top, bottom);
    }

    @Override
    public void text(String s, int x, int y, int argb, boolean shadow) {
        if (graphics != null) graphics.drawString(font, plain(s), x, y, argb, shadow);
    }

    @Override
    public int textWidth(String s) {
        return font.width(plain(s));
    }

    @Override
    public void pushClip(int x0, int y0, int x1, int y1) {
        if (graphics == null) return;
        // 1.21.4 lets a clip follow the current transform and 1.21.3 does not, so it is always worked out here
        PoseStack pose = graphics.pose();
        Vector3f from = pose.last().pose().transformPosition(new Vector3f(x0, y0, 0));
        Vector3f to = pose.last().pose().transformPosition(new Vector3f(Math.max(x0, x1), Math.max(y0, y1), 0));
        pose.pushPose();
        pose.last().pose().identity();
        graphics.enableScissor(Math.round(from.x), Math.round(from.y), Math.round(to.x), Math.round(to.y));
        pose.popPose();
    }

    @Override
    public void popClip() {
        if (graphics != null) graphics.disableScissor();
    }

    @Override
    public void pushTransform(float x, float y, float scale) {
        if (graphics == null) return;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
    }

    @Override
    public void popTransform() {
        if (graphics != null) graphics.pose().popPose();
    }

    @Override
    public int guiScale() {
        return (int) Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override
    public void nextLayer() {
        if (graphics == null) return;
        // Text has a little depth here, which would keep it above whatever is drawn over it later
        graphics.flush();
        Gpu.clearDepth();
    }
}
