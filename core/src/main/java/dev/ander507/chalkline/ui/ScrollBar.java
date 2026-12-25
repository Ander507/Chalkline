package dev.ander507.chalkline.ui;

final class ScrollBar {
    private ScrollBar() { }

    static void draw(Ui ui, int x, int y, int h, double top, double shown, double total) {
        if (total <= shown) return;
        int size = Math.max(10, (int) (h * shown / total));
        int at = y + (int) Math.round((h - size) * top / (total - shown));
        ui.c.fill(x, y, x + 2, y + h, Ui.PANEL);
        ui.c.fill(x, at, x + 2, at + size, Ui.FAINT);
    }
}
