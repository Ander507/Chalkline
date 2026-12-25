package dev.ander507.chalkline.ui;

/** One control. Widgets are rebuilt whenever data changes; anything that must survive lives in the page or is matched by id. */
public abstract class Widget {
    public int x, y, w, h;
    public String id = "";
    public String tip = "";
    public boolean enabled = true;
    /** The scrolling area this lies in, or null. While it does, {@link #y} follows the scroll position. */
    Area area;
    int baseY;

    protected Widget(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public abstract void render(Ui ui, boolean hovered, boolean focused);

    /** Returns true when the press was used. */
    public boolean press(double mx, double my, int button) {
        return false;
    }

    public void drag(double mx, double my) { }

    public void release() { }

    public boolean scroll(double mx, double my, double amount) {
        return false;
    }

    public boolean key(Key key, boolean shift, boolean ctrl) {
        return false;
    }

    public boolean type(int codePoint) {
        return false;
    }

    /** Can be reached with Tab. */
    public boolean focusable() {
        return enabled;
    }

    /** Typing goes here, so letter shortcuts must not fire. */
    public boolean textInput() {
        return false;
    }

    /** Holds input that was not saved yet. */
    public boolean dirty() {
        return false;
    }

    /** Lost the keyboard focus or is about to be replaced. */
    public void blur() { }

    /** Takes over cursor and scroll state from the widget it replaces after a rebuild. */
    public void adopt(Widget old) { }

    public String tipAt(double mx, double my) {
        return tip;
    }

    public boolean contains(double mx, double my) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    @SuppressWarnings("unchecked")
    public <T extends Widget> T id(String id) {
        this.id = id;
        return (T) this;
    }

    @SuppressWarnings("unchecked")
    public <T extends Widget> T tip(String tip) {
        this.tip = tip;
        return (T) this;
    }

    @SuppressWarnings("unchecked")
    public <T extends Widget> T enabled(boolean enabled) {
        this.enabled = enabled;
        return (T) this;
    }
}
