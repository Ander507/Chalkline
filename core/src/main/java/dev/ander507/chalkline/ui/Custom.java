package dev.ander507.chalkline.ui;

/** Something that is only drawn: a label, icon, preview or divider. */
final class Custom extends Widget {
    interface Painter {
        void paint(Ui ui, int x, int y, int w, int h);
    }

    private final Painter painter;

    Custom(int x, int y, int w, int h, Painter painter) {
        super(x, y, w, h);
        this.painter = painter;
    }

    @Override
    public void render(Ui ui, boolean hovered, boolean focused) {
        painter.paint(ui, x, y, w, h);
    }

    @Override
    public boolean focusable() {
        return false;
    }
}
