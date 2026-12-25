package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Stopwatch;
import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.model.PracticeSession;
import dev.ander507.chalkline.model.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Attempts the player records by hand, and the stopwatch. */
final class PracticePage extends Page {
    private UUID selected;

    PracticePage(MenuView menu) {
        super(menu);
    }

    @Override
    protected void content() {
        List<PracticeSession> all = new ArrayList<>(ws().sessions());
        all.sort(Comparator.comparingLong(PracticeSession::created).reversed());
        if (ws().session(selected) == null) selected = app.practice() != null ? app.practice().id() : all.isEmpty() ? null : all.get(0).id();
        if (showList()) list(all);
        Form f = details("practice" + selected);
        if (f == null) return;
        PracticeSession s = ws().session(selected);
        if (s == null) f.text(t("practice.help"), Ui.FAINT);
        else form(f, s);
        endScroll();
    }

    private void list(List<PracticeSession> all) {
        int lw = listWidth(), watch = 66;
        add(new Custom(x, y, lw, watch - 4, (u, px, py, pw, ph) -> {
            Stopwatch w = app.stopwatch();
            long ms = w.millis(System.nanoTime());
            u.frame(px, py, pw, ph, Ui.WELL, Ui.LINE);
            u.c.pushTransform(px + 6, py + 6, 2);
            u.text(Stopwatch.format(ms), 0, 0, w.running() ? Ui.TEXT : Ui.SOFT);
            u.c.popTransform();
            u.text(t("practice.ticks", Stopwatch.ticks(ms)), px + 6, py + 26, pw - 12, u.muted());
        })).tip(t("practice.ticks.tooltip"));
        int bw = (lw - 12 - 6) / 3;
        boolean run = app.stopwatch().running();
        add(new Button(x + 6, y + 40, bw, null, t(run ? "practice.stop" : "practice.start"), () -> {
            app.stopwatch().toggle(System.nanoTime());
            menu.changed();
        })).id("watch");
        add(new Button(x + 9 + bw, y + 40, bw, null, t("practice.lap"), () -> {
            app.stopwatch().lap(System.nanoTime());
            menu.changed();
        })).id("lap").enabled(run);
        add(new Button(x + 12 + 2 * bw, y + 40, lw - 18 - 2 * bw, null, t("reset"), () -> {
            app.stopwatch().reset();
            menu.changed();
        })).id("resetwatch").enabled(app.stopwatch().used());
        add(new ListBox<>(x, y + watch, lw, h - watch - 19, "sessions", all, 22, (u, s, rx, ry, rw, hovered) -> {
            boolean active = s.equals(app.practice());
            u.icon("UI_PRACTICE", rx, ry + 5, active ? Ui.CYAN : Ui.MUTED);
            u.text(s.name(), rx + 17, ry + 2, rw - 17, Ui.TEXT);
            PracticeSession.Stats st = s.stats();
            u.text(st.total() == 0 ? t("practice.no_attempts") : t("practice.summary", st.successes(), st.total(), Math.round(st.successRate() * 100)), rx + 17, ry + 12, rw - 17, u.muted());
        }).empty(t("practice.none")).selected(s -> s.id().equals(selected)).onClick(c -> {
            selected = c.item().id();
            if (narrow() && c.fromRight() != lw) openDetails();
            menu.changed();
        }));
        String n = t("practice.new");
        add(new Button(x, y + h - Ui.ROW, Math.min(lw, Button.width(ui.c, "UI_PLUS", n)), "UI_PLUS", n, () -> menu.open(new Modal.Prompt(menu, n, "", Text.NAME, t("create"), name -> {
            PracticeSession s = new PracticeSession(UUID.randomUUID(), name, "", List.of(), System.currentTimeMillis());
            app.apply(Edit.create("chalkline.edit.add_session", s));
            app.practice(s);
            selected = s.id();
            openDetails();
        })))).id("newsession");
    }

    private void change(String key, UUID id, UnaryOperator<PracticeSession> op) {
        PracticeSession s = ws() == null ? null : ws().session(id);
        if (s != null) app.apply(Edit.update("chalkline.edit." + key, s, op.apply(s)));
    }

    private void form(Form f, PracticeSession s) {
        UUID id = s.id();
        boolean active = s.equals(app.practice());
        PracticeSession.Stats st = s.stats();
        f.heading(s.name());
        f.buttons(f.button(active ? "UI_CLOSE" : "UI_PLAY", t(active ? "practice.deactivate" : "practice.activate"), () -> {
            app.practice(active ? null : ws().session(id));
            menu.changed();
        }).kind(active ? Button.Kind.NORMAL : Button.Kind.PRIMARY).tip(t("practice.activate.tooltip", app.keyName(Action.PRACTICE_SUCCESS), app.keyName(Action.PRACTICE_FAIL))));
        if (active) f.buttons(f.button("CHECK", t("practice.success"), () -> app.recordAttempt(true)).iconColor(Ui.GREEN),
                f.button("CROSS", t("practice.fail"), () -> app.recordAttempt(false)).iconColor(Ui.RED));
        row(f, t("practice.attempts"), Integer.toString(st.total()));
        row(f, t("practice.rate"), st.total() == 0 ? "-" : Math.round(st.successRate() * 100) + "%  (" + st.successes() + ")");
        row(f, t("practice.streak"), st.streak() + "  (" + t("practice.best", st.bestStreak()) + ")");
        row(f, t("practice.best_time"), st.bestMillis() <= 0 ? "-" : Stopwatch.format(st.bestMillis()));
        f.gap(3);
        List<PracticeSession.Attempt> recent = new ArrayList<>(s.attempts().subList(Math.max(0, s.attempts().size() - 100), s.attempts().size()));
        java.util.Collections.reverse(recent);
        add(new ListBox<>(f.x, f.y, f.w, 72, "attempts" + id, recent, 14, (u, a, rx, ry, rw, hovered) -> {
            u.icon(a.success() ? "CHECK" : "CROSS", rx, ry + 1, a.success() ? Ui.GREEN : Ui.RED);
            u.text(t(a.success() ? "practice.success" : "practice.fail"), rx + 17, ry + 3, rw / 2, Ui.SOFT);
            if (a.millis() > 0) u.text(Stopwatch.format(a.millis()), rx + rw * 2 / 3, ry + 3, rw / 3, u.muted());
        }).empty(t("practice.no_attempts")));
        f.y += 75;
        f.field("name" + id, t("name"), s.name(), Text.NAME, v -> {
            if (!v.isBlank()) change("rename", id, o -> o.withText(v, o.notes()));
            menu.changed();
        });
        f.area("notes" + id, t("practice.notes"), s.notes(), Text.BODY, 46, v -> change("text", id, o -> o.withText(o.name(), v)));
        f.buttons(f.button("UI_UNDO", t("practice.undo_last"), () -> change("attempt", id, PracticeSession::withoutLastAttempt)).enabled(!s.attempts().isEmpty()),
                f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER));
    }

    private void row(Form f, String name, String value) {
        label(name, f.x, f.y, f.w / 2, ui.muted());
        label(value, f.x + f.w / 2, f.y, f.w / 2, Ui.TEXT);
        f.y += 11;
    }

    @Override
    protected void deletePressed() {
        PracticeSession s = ws() == null ? null : ws().session(selected);
        if (s == null) return;
        menu.confirmDelete(s.attempts().size(), t("delete_named", s.name()), t("practice.delete_text", s.attempts().size()),
                () -> app.apply(new Edit("chalkline.edit.remove_session", List.of(new Change(s, null)))));
    }
}
