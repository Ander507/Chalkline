package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.app.Action;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Turns Minecraft's drawing and input callbacks, whose shape differs between versions, into plain numbers. */
abstract class ScreenBase extends Screen {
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

    /** Without this the game sends key presses but no typed characters. */
    void textInput(boolean on) {
        this.minecraft.onTextInputFocusChange(this, on);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (dimsWorld()) super.extractBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        draw(new GuiCanvas(graphics), mouseX, mouseY);
    }

    @Override
    public boolean isInGameUi() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // The shortcut key follows the keyboard layout, so ctrl+Z is the key printed "Z"
        pressed(event.key(), event.shortcutKey(), event.hasShiftDown(), event.hasControlDownWithQuirk(), event.hasAltDown());
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        released(ChalklineClient.get().keys().matching(event));
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        typed(event.codepoint());
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        mouseDown(event.x(), event.y(), event.button());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        mouseUp(event.x(), event.y(), event.button(), ChalklineClient.get().keys().matching(event));
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        mouseDrag(event.x(), event.y(), event.button());
        return true;
    }
}
