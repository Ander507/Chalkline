package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.ui.Key;
import dev.ander507.chalkline.ui.View;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The one real screen behind every {@link View}. */
public final class ChalklineScreen extends ScreenBase {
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
        textInput(true);
        view.resize(new GuiCanvas(null), this.width, this.height);
    }

    @Override
    public void added() {
        suspended = false;
    }

    @Override
    public void removed() {
        textInput(false);
        if (!suspended) discard();
    }

    @Override
    boolean dimsWorld() {
        return view.dimsWorld();
    }

    @Override
    void draw(GuiCanvas canvas, int mouseX, int mouseY) {
        view.render(canvas, mouseX, mouseY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    void pressed(int code, int letter, boolean shift, boolean ctrl, boolean alt) {
        boolean consumed = view.keyDown(key(code, letter), shift, ctrl, alt);
        if (!consumed && code == InputConstants.KEY_ESCAPE) onClose();
    }

    private static Key key(int code, int letter) {
        Key special = Keycodes.special(code);
        if (special != Key.OTHER) return special;
        return switch (letter) {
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
    void released(List<Action> actions) {
        if (actions.isEmpty()) view.actionReleased(null);
        else actions.forEach(view::actionReleased);
    }

    @Override
    void typed(int codePoint) {
        view.charTyped(codePoint);
    }

    /** Views count buttons as 0 left, 1 right, 2 middle; Minecraft's own numbers differ between versions. */
    private static int button(int b) {
        if (b == InputConstants.MOUSE_BUTTON_LEFT) return 0;
        if (b == InputConstants.MOUSE_BUTTON_RIGHT) return 1;
        if (b == InputConstants.MOUSE_BUTTON_MIDDLE) return 2;
        return b - 1;
    }

    @Override
    void mouseDown(double x, double y, int button) {
        view.mouseDown(x, y, button(button));
    }

    @Override
    void mouseUp(double x, double y, int button, List<Action> actions) {
        view.mouseUp(x, y, button(button));
        actions.forEach(view::actionReleased);
    }

    @Override
    void mouseDrag(double x, double y, int button) {
        view.mouseDrag(x, y, button(button));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        // Holding shift turns the wheel into a sideways one on some systems
        view.scroll(x, y, vertical != 0 ? vertical : horizontal);
        return true;
    }
}
