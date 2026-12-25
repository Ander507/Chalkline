package dev.ander507.chalkline.ui;

/**
 * A full-screen interface shown by Minecraft's screen system. The adapter owns the real Screen and forwards to this.
 * Mouse coordinates are GUI pixels.
 */
public interface View {
    /** Read by the narrator when the screen opens. */
    String title();

    /** Called when shown and whenever the size changes. */
    void resize(Canvas measure, int width, int height);

    void render(Canvas c, int mouseX, int mouseY);

    boolean mouseDown(double x, double y, int button);

    void mouseUp(double x, double y, int button);

    void mouseDrag(double x, double y, int button);

    void scroll(double x, double y, double amount);

    /** Shift, ctrl and alt describe modifiers held. Ctrl is Command on macOS. */
    boolean keyDown(Key key, boolean shift, boolean ctrl, boolean alt);

    /** Called with the action whose key was released, for hold-to-open screens; null when it is no Chalkline key. */
    default void actionReleased(dev.ander507.chalkline.app.Action action) { }

    void charTyped(int codePoint);

    /** Escape was pressed and nothing consumed it, or another screen replaced this one. */
    default void closed() { }

    /** True to darken and blur the world behind the screen the way Minecraft's own menus do. */
    default boolean dimsWorld() {
        return true;
    }
}
