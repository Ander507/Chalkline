package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.ui.Key;
import dev.ander507.chalkline.ui.View;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The one real screen behind every {@link View}. */
public final class ChalklineScreen extends Screen {
    private final View view;
    /** Where closing leads: a mod list, or null for the game. */
    private final Screen parent;
    private boolean suspended;
    private boolean closed;

    ChalklineScreen(View view, Screen parent) {
        super(Component.literal(view.title()));
        this.view = view;
        this.parent = parent;
    }

    Screen parent() {
        return parent;
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }

    View view() {
        return view;
    }

    void suspend() {
        suspended = true;
    }

    void discard() {
        if (closed) return;
        closed = true;
        view.closed();
    }

    @Override
    protected void init() {
        suspended = false;
        // Without this the game sends key presses but no typed characters
        this.minecraft.onTextInputFocusChange(this, true);
        view.resize(new GuiCanvas(null), this.width, this.height);
    }

    @Override
    public void added() {
        suspended = false;
    }

    @Override
    public void removed() {
        this.minecraft.onTextInputFocusChange(this, false);
        if (!suspended) discard();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        if (view.dimsWorld()) super.extractBackground(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        view.render(new GuiCanvas(graphics), graphics.mouseX(), graphics.mouseY());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean consumed = view.keyDown(key(event), event.hasShiftDown(), event.hasControlDownWithQuirk(), event.hasAltDown());
        if (!consumed && event.isEscape()) onClose();
        return true;
    }

    private static Key key(KeyEvent event) {
        Key special = Keycodes.special(event.key());
        if (special != Key.OTHER) return special;
        // The shortcut key follows the keyboard layout, so ctrl+Z is the key printed "Z"
        return switch (event.shortcutKey()) {
            case 'a' -> Key.A;
            case 'c' -> Key.C;
            case 'd' -> Key.D;
            case 'f' -> Key.F;
            case 'v' -> Key.V;
            case 'x' -> Key.X;
            case 'y' -> Key.Y;
            case 'z' -> Key.Z;
            default -> Key.OTHER;
        };
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        List<Action> actions = ChalklineClient.get().keys().matching(event);
        if (actions.isEmpty()) view.actionReleased(null);
        else actions.forEach(view::actionReleased);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        view.charTyped(event.codepoint());
        return true;
    }

    /** Views count buttons as 0 left, 1 right, 2 middle; Minecraft's own numbers differ between versions. */
    private static int button(MouseButtonEvent event) {
        int b = event.button();
        if (b == InputConstants.MOUSE_BUTTON_LEFT) return 0;
        if (b == InputConstants.MOUSE_BUTTON_RIGHT) return 1;
        if (b == InputConstants.MOUSE_BUTTON_MIDDLE) return 2;
        return b - 1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        view.mouseDown(event.x(), event.y(), button(event));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        view.mouseUp(event.x(), event.y(), button(event));
        ChalklineClient.get().keys().matching(event).forEach(view::actionReleased);
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        view.mouseDrag(event.x(), event.y(), button(event));
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        // Holding shift turns the wheel into a sideways one on some systems
        view.scroll(x, y, vertical != 0 ? vertical : horizontal);
        return true;
    }
}
