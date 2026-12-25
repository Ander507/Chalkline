package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.ui.Canvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** {@link Canvas} over Minecraft's GUI drawing. Without graphics it can only measure. */
public final class GuiCanvas implements Canvas {
    private final GuiGraphicsExtractor graphics;
    private final Font font = Minecraft.getInstance().font;

    public GuiCanvas(GuiGraphicsExtractor graphics) {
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
        if (graphics != null) graphics.text(font, plain(s), x, y, argb, shadow);
    }

    @Override
    public int textWidth(String s) {
        return font.width(plain(s));
    }

    @Override
    public void pushClip(int x0, int y0, int x1, int y1) {
        // Already follows the current transform and intersects with the clip around it
        if (graphics != null) graphics.enableScissor(x0, y0, Math.max(x0, x1), Math.max(y0, y1));
    }

    @Override
    public void popClip() {
        if (graphics != null) graphics.disableScissor();
    }

    @Override
    public void pushTransform(float x, float y, float scale) {
        if (graphics == null) return;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
    }

    @Override
    public void popTransform() {
        if (graphics != null) graphics.pose().popMatrix();
    }

    @Override
    public int guiScale() {
        return (int) Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override
    public void nextLayer() {
        if (graphics != null) graphics.nextStratum();
    }
}
