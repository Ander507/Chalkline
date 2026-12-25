package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.app.Action;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Turns Minecraft's drawing and input callbacks, whose shape differs between versions, into plain numbers. */
abstract class ScreenBase extends Screen {
    private char half;

    ScreenBase(Component title) {
        super(title);
    }

    abstract boolean dimsWorld();

    abstract void draw(GuiCanvas canvas, int mouseX, int mouseY);

    /** @param letter the lower case letter printed on the key, or anything else */
    abstract void pressed(int code, int letter, boolean shift, boolean ctrl, boolean alt);

    abstract void released(List<Action> actions);

    abstract void typed(int codePoint);

    abstract void mouseDown(double x, double y, int button);

    abstract void mouseUp(double x, double y, int button, List<Action> actions);

    abstract void mouseDrag(double x, double y, int button);

    /** Newer versions must be told to send typed characters; this one always does. */
    void textInput(boolean on) { }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (dimsWorld()) super.renderBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        draw(new GuiCanvas(graphics), mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int code, int scanCode, int modifiers) {
        // The shortcut key follows the keyboard layout, so ctrl+Z is the key printed "Z"
        String printed = GLFW.glfwGetKeyName(code, scanCode);
        int letter = printed != null && printed.length() == 1 ? printed.charAt(0) : code;
        pressed(code, Character.toLowerCase(letter), shift(modifiers), control(modifiers), (modifiers & GLFW.GLFW_MOD_ALT) != 0);
        return true;
    }

    private static boolean shift(int modifiers) {
        return (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
    }

    private static boolean control(int modifiers) {
        return (modifiers & (Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL)) != 0;
    }

    @Override
    public boolean keyReleased(int code, int scanCode, int modifiers) {
        released(ChalklineClient.get().keys().matching(code, scanCode));
        return true;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        // Characters outside the basic plane arrive as two halves
        if (Character.isHighSurrogate(c)) {
            half = c;
            return true;
        }
        typed(Character.isLowSurrogate(c) && half != 0 ? Character.toCodePoint(half, c) : c);
        half = 0;
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        mouseDown(x, y, button);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        mouseUp(x, y, button, ChalklineClient.get().keys().matchingMouse(button));
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        mouseDrag(x, y, button);
        return true;
    }
}
