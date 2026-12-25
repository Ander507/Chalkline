package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Chalkline;
import dev.ander507.chalkline.app.Hit;
import dev.ander507.chalkline.app.Stopwatch;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.PracticeSession;
import dev.ander507.chalkline.model.Preset;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.store.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Everything drawn over the game while playing. All of it is off or empty until the player starts something. */
public final class Hud {
    private static final int BACK = 0xB3101113;

    private record Line(String text, int color) { }

    private final Chalkline app;
    private int toolTicks;
    private final int[] used = new int[4];

    public Hud(Chalkline app) {
        this.app = app;
    }

    public void toolChanged() {
        toolTicks = 40;
    }

    public void tick() {
        if (toolTicks > 0) toolTicks--;
    }

    public void render(Canvas c, int width, int height) {
        if (app.workspace() == null) return;
        Ui ui = new Ui(c, app.settings().highContrast.get());
        java.util.Arrays.fill(used, 0);
        tool(ui, width, height);
        route(ui, width);
        sequence(ui, width, height);
        stopwatch(ui, width, height);
    }

    private void tool(Ui ui, int width, int height) {
        Settings.ToolHud mode = app.settings().toolHud.get();
        Preset p = app.tool();
        String s = app.presetName(p) + "  " + app.tr(p.type().key()) + (p.type() == MarkerType.NUMBER ? " " + app.nextNumber() : "");
        int w = ui.c.textWidth(s) + 23;
        if (mode == Settings.ToolHud.ALWAYS) chip(ui, p, s, app.settings().hudOffsetX.get(), height - 18, w);
        else if (mode == Settings.ToolHud.ON_CHANGE && toolTicks > 0) chip(ui, p, s, (width - w) / 2, height / 2 + 18, w);
        if (app.settings().showPrecision.get() && p.type() == MarkerType.POINT && !app.settings().hideCoordinates.get()) {
            Hit h = app.platform().target(app.settings().reach.get());
            if (h != null) {
                String at = String.format(Locale.ROOT, "%.3f  %.3f  %.3f", h.hx(), h.hy(), h.hz());
                int tw = ui.c.textWidth(at);
                ui.c.fill((width - tw) / 2 - 3, height / 2 + 36, (width + tw) / 2 + 3, height / 2 + 48, BACK);
                ui.text(at, (width - tw) / 2, height / 2 + 38, Ui.SOFT);
            }
        }
    }

    private void chip(Ui ui, Preset p, String s, int x, int y, int w) {
        ui.c.fill(x, y, x + w, y + 14, BACK);
        Page.styleIcon(ui, p.type(), p.style(), x + 2, y + 1);
        ui.text(s, x + 18, y + 3, Ui.TEXT);
    }

    private void route(Ui ui, int width) {
        Route r = app.recordingRoute();
        if (r == null) return;
        String s = app.tr("chalkline.hud.route", r.name(), r.points().size());
        String k = app.tr("chalkline.hud.route_keys", app.keyName(Action.MARK));
        int w = Math.max(ui.c.textWidth(s) + 15, ui.c.textWidth(k)) + 8, x = (width - w) / 2;
        ui.c.fill(x, 4, x + w, 28, BACK);
        ui.icon("UI_ROUTES", x + 3, 5, r.color() | 0xFF000000);
        ui.text(s, x + 18, 7, Ui.TEXT);
        ui.text(k, x + 4, 18, ui.muted());
    }

    private void sequence(Ui ui, int width, int height) {
        Sequence s = app.runner().current(app.workspace());
        if (s == null || app.runner().hudHidden()) return;
        int step = app.runner().step(), total = s.steps().size();
        List<Line> lines = new ArrayList<>();
        String head = s.name() + "  " + Math.min(step + 1, total) + "/" + total;
        if (step >= total) {
            lines.add(new Line(app.tr("chalkline.hud.finished"), Ui.GREEN));
        } else {
            if (app.runner().paused()) lines.add(new Line(app.tr("chalkline.hud.paused"), 0xFFFBBF24));
            for (String l : Ui.wrap(ui.c, name(s.steps().get(step)), 150)) lines.add(new Line(l, Ui.TEXT));
            if (step + 1 < total) lines.add(new Line(Ui.fit(ui.c, app.tr("chalkline.hud.next", name(s.steps().get(step + 1))), 150), ui.muted()));
        }
        panel(ui, app.settings().sequenceHudCorner.get(), width, height, head, lines, total == 0 ? 0 : step / (double) total);
    }

    private String name(Sequence.Step st) {
        if (!st.text().isEmpty()) return st.text();
        Marker m = app.workspace().marker(st.markerId());
        if (m == null) return app.tr("chalkline.ui.sequences.empty_step");
        return !m.label().isEmpty() ? m.label() : app.tr(m.type().key()) + (m.type() == MarkerType.NUMBER ? " " + m.number() : "");
    }

    private void stopwatch(Ui ui, int width, int height) {
        Stopwatch w = app.stopwatch();
        PracticeSession p = app.practice();
        if (!w.used() && p == null) return;
        List<Line> lines = new ArrayList<>();
        long ms = w.millis(System.nanoTime());
        List<Long> laps = w.laps();
        for (int i = Math.max(0, laps.size() - 3); i < laps.size(); i++) {
            lines.add(new Line((i + 1) + ".  " + Stopwatch.format(laps.get(i) - (i == 0 ? 0 : laps.get(i - 1))), ui.muted()));
        }
        if (p != null) {
            PracticeSession.Stats st = p.stats();
            lines.add(new Line(Ui.fit(ui.c, p.name(), 120), Ui.SOFT));
            lines.add(new Line(app.tr("chalkline.ui.practice.summary", st.successes(), st.total(), Math.round(st.successRate() * 100)), ui.muted()));
        }
        panel(ui, app.settings().stopwatchHudCorner.get(), width, height, Stopwatch.format(ms) + "  (" + Stopwatch.ticks(ms) + "t)", lines, -1);
    }

    /** @param progress 0..1, or negative for no bar */
    private void panel(Ui ui, Settings.Corner corner, int width, int height, String head, List<Line> lines, double progress) {
        int w = ui.c.textWidth(head);
        for (Line l : lines) w = Math.max(w, ui.c.textWidth(l.text));
        w += 8;
        int h = 15 + lines.size() * 10 + (progress >= 0 ? 3 : 0), ox = app.settings().hudOffsetX.get(), oy = app.settings().hudOffsetY.get();
        boolean right = corner == Settings.Corner.TOP_RIGHT || corner == Settings.Corner.BOTTOM_RIGHT;
        boolean bottom = corner == Settings.Corner.BOTTOM_LEFT || corner == Settings.Corner.BOTTOM_RIGHT;
        int stack = used[corner.ordinal()];
        used[corner.ordinal()] += h + 3;
        int x = right ? width - ox - w : ox, y = bottom ? height - oy - h - stack : oy + stack;
        ui.c.fill(x, y, x + w, y + h, BACK);
        ui.text(head, x + 4, y + 4, Ui.CYAN);
        for (int i = 0; i < lines.size(); i++) ui.text(lines.get(i).text, x + 4, y + 15 + i * 10, lines.get(i).color);
        if (progress >= 0) {
            ui.c.fill(x, y + h - 2, x + w, y + h, 0xFF33333A);
            ui.c.fill(x, y + h - 2, x + (int) Math.round(w * progress), y + h, Ui.CYAN);
        }
    }
}
