package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Chalkline;
import dev.ander507.chalkline.app.Platform;
import dev.ander507.chalkline.geom.Colors;
import dev.ander507.chalkline.model.Preset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Shown while the wheel key is held. Letting go picks the slot under the mouse; the middle keeps the current tool. */
public final class WheelView implements View {
    private record Run(int x0, int y, int x1) { }

    private final Chalkline app;
    private final List<Preset> slots = new ArrayList<>();
    private final List<List<Run>> shapes = new ArrayList<>();
    private int cx, cy, outer, inner;
    private int hover = -1;
    private boolean done;

    public WheelView(Chalkline app) {
        this.app = app;
        List<UUID> wheel = app.presets().wheel();
        for (int i = 0; i < Math.min(wheel.size(), app.settings().wheelSlots.get()); i++) {
            Preset p = app.presets().find(wheel.get(i));
            if (p != null) slots.add(p);
        }
    }

    @Override
    public String title() {
        return app.tr("key.chalkline.wheel");
    }

    @Override
    public boolean dimsWorld() {
        return false;
    }

    @Override
    public void resize(Canvas measure, int width, int height) {
        cx = width / 2;
        cy = height / 2;
        outer = Math.min(app.settings().wheelSize.get(), Math.min(width, height) / 2 - 18);
        inner = outer * 45 / 100;
        shapes.clear();
        for (int i = 0; i < slots.size(); i++) shapes.add(new ArrayList<>());
        // One horizontal run per row and slot; a gap of a pixel and a half separates neighbours
        for (int y = -outer; y < outer; y++) {
            int from = 0, slot = -1;
            for (int x = -outer; x <= outer; x++) {
                int now = x == outer ? -1 : slotAt(x + 0.5, y + 0.5, true);
                if (now == slot) continue;
                if (slot >= 0) shapes.get(slot).add(new Run(from, y, x));
                from = x;
                slot = now;
            }
        }
    }

    private int slotAt(double x, double y, boolean drawn) {
        int n = slots.size();
        double r = Math.sqrt(x * x + y * y);
        if (n == 0 || r < (drawn ? inner : inner * 0.6) || drawn && r > outer) return -1;
        double turn = (Math.atan2(x, -y) / (2 * Math.PI) + 1 + 0.5 / n) % 1 * n;
        int slot = (int) turn % n;
        if (drawn && n > 1) {
            double side = (turn - Math.floor(turn) - 0.5) * 2 * Math.PI / n;
            if (r * Math.sin(Math.PI / n - Math.abs(side)) < 1) return -1;
        }
        return slot;
    }

    @Override
    public void render(Canvas c, int mouseX, int mouseY) {
        int was = hover;
        hover = slotAt(mouseX - cx, mouseY - cy, false);
        if (hover != was && hover >= 0) app.sound(Platform.Sound.CLICK);
        Ui ui = new Ui(c, app.settings().highContrast.get());
        for (int i = 0; i < shapes.size(); i++) {
            Preset p = slots.get(i);
            int line = p.style().lineColor() | 0xFF000000;
            int fill = i == hover ? 0xF52E2E33 : ui.highContrast ? 0xF5101113 : 0xD9101113;
            for (Run r : shapes.get(i)) c.fill(cx + r.x0, cy + r.y, cx + r.x1, cy + r.y + 1, fill);
            double a = 2 * Math.PI * i / slots.size(), mid = (outer + inner) / 2.0;
            int ix = cx + (int) Math.round(Math.sin(a) * mid) - 6, iy = cy - (int) Math.round(Math.cos(a) * mid) - 6;
            if (Colors.luminance(line) < 0.03f) c.fill(ix - 2, iy - 2, ix + 14, iy + 14, 0xFF52525B);
            // Without shape hints every slot is a plain colour; with them, its symbol
            if (app.settings().shapeHints.get()) Page.styleIcon(ui, p.type(), p.style(), ix, iy);
            else c.fill(ix, iy, ix + 12, iy + 12, line);
            c.fill(ix, iy + 15, ix + 12, iy + 17, line);
        }
        Preset now = hover >= 0 ? slots.get(hover) : app.tool();
        int tw = inner * 2 - 8;
        if (slots.isEmpty()) {
            ui.centered(app.tr("chalkline.ui.wheel.empty"), cx, cy - 4, 300, Ui.TEXT);
            return;
        }
        String name = app.presetName(now), type = app.tr(now.type().key());
        int bw = Math.min(tw, Math.max(c.textWidth(name), c.textWidth(type))) + 8;
        c.fill(cx - bw / 2, cy - 12, cx + bw / 2, cy + 12, 0xD9101113);
        ui.centered(name, cx, cy - 9, tw, hover >= 0 ? Ui.TEXT : Ui.SOFT);
        ui.centered(type, cx, cy + 2, tw, ui.muted());
    }

    private void finish(boolean pick) {
        if (done) return;
        done = true;
        if (pick && hover >= 0) app.select(slots.get(hover));
        app.platform().open(null);
    }

    @Override
    public void actionReleased(Action action) {
        if (action == Action.WHEEL) finish(true);
    }

    @Override
    public boolean mouseDown(double x, double y, int button) {
        hover = slotAt(x - cx, y - cy, false);
        finish(button == 0);
        return true;
    }

    @Override
    public void mouseUp(double x, double y, int button) { }

    @Override
    public void mouseDrag(double x, double y, int button) { }

    /** Scrolling changes the kind of mark without leaving the wheel. */
    @Override
    public void scroll(double x, double y, double amount) {
        if (amount != 0) app.press(amount > 0 ? Action.PREVIOUS_TYPE : Action.NEXT_TYPE);
    }

    @Override
    public boolean keyDown(Key key, boolean shift, boolean ctrl, boolean alt) {
        if (key != Key.ESCAPE) return false;
        finish(false);
        return true;
    }

    @Override
    public void charTyped(int codePoint) { }
}
