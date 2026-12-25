package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Marking;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.model.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

final class SequencesPage extends Page {
    private UUID selected;
    private int step = -1;

    SequencesPage(MenuView menu) {
        super(menu);
    }

    @Override
    protected void content() {
        List<Sequence> all = new ArrayList<>(ws().sequences());
        all.sort(Comparator.comparing((Sequence s) -> s.name().toLowerCase(java.util.Locale.ROOT)));
        if (ws().sequence(selected) == null) selected = all.isEmpty() ? null : all.get(0).id();
        if (showList()) {
            int lw = listWidth();
            add(new ListBox<>(x, y, lw, h - 19, "sequences", all, 22, (u, s, rx, ry, rw, hovered) -> {
                boolean running = s.equals(app.runner().current(app.workspace()));
                u.icon(running ? "UI_PLAY" : "UI_SEQUENCES", rx, ry + 5, running ? Ui.CYAN : Ui.MUTED);
                u.text(s.name(), rx + 17, ry + 2, rw - 17, Ui.TEXT);
                u.text(t("sequences.steps", s.steps().size()), rx + 17, ry + 12, rw - 17, u.muted());
            }).empty(t("sequences.none")).selected(s -> s.id().equals(selected)).onClick(c -> {
                if (!c.item().id().equals(selected)) step = -1;
                selected = c.item().id();
                if (narrow() && c.fromRight() != lw) openDetails();
                menu.changed();
            }));
            String n = t("sequences.new");
            add(new Button(x, y + h - Ui.ROW, Math.min(lw, Button.width(ui.c, "UI_PLUS", n)), "UI_PLUS", n, () -> menu.open(new Modal.Prompt(menu, n, "", Text.NAME, t("create"), name -> {
                Sequence s = new Sequence(UUID.randomUUID(), ws().activeProfile().id(), name, "", List.of(), System.currentTimeMillis());
                app.apply(Edit.create("chalkline.edit.add_sequence", s));
                selected = s.id();
                step = -1;
            })))).id("newsequence").enabled(ws().activeProfile() != null && !ws().activeProfile().locked());
        }
        Form f = details("sequence" + selected);
        if (f == null) return;
        Sequence s = ws().sequence(selected);
        if (s == null) f.text(t("sequences.help"), Ui.FAINT);
        else form(f, s);
        endScroll();
    }

    private void change(String key, UUID id, UnaryOperator<Sequence> op) {
        Sequence s = ws() == null ? null : ws().sequence(id);
        if (s == null) return;
        if (ws().locked(s)) {
            menu.notice(t("unlock_first"));
            return;
        }
        app.apply(Edit.update("chalkline.edit." + key, s, op.apply(s)));
    }

    private void form(Form f, Sequence s) {
        UUID id = s.id();
        boolean running = s.equals(app.runner().current(ws()));
        f.heading(s.name());
        f.buttons(running ? f.button("UI_CLOSE", t("sequences.stop"), () -> {
                    app.runner().stop(ws());
                    menu.changed();
                }) : f.button("UI_PLAY", t("sequences.start"), () -> {
                    app.runner().start(ws(), ws().sequence(id));
                    app.platform().open(null);
                }).kind(Button.Kind.PRIMARY).enabled(!s.steps().isEmpty()),
                f.button("UI_COPY", t("duplicate"), () -> {
                    Sequence v = ws().sequence(id);
                    Sequence n = v.withParent(UUID.randomUUID(), v.profileId()).withText(t("copy_of", v.name()), v.description());
                    app.apply(Edit.create("chalkline.edit.add_sequence", n));
                    selected = n.id();
                }),
                f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER));
        f.text(t("sequences.keys", app.keyName(Action.SEQUENCE_NEXT), app.keyName(Action.SEQUENCE_PREVIOUS)), ui.muted());
        f.field("name" + id, t("name"), s.name(), Text.NAME, v -> {
            if (!v.isBlank()) change("rename", id, o -> o.withText(v, o.description()));
            menu.changed();
        });
        f.field("desc" + id, t("description"), s.description(), Text.LINE, v -> change("text", id, o -> o.withText(o.name(), v)));

        f.heading(t("sequences.steps", s.steps().size()));
        step = Math.min(step, s.steps().size() - 1);
        List<Integer> index = new ArrayList<>();
        for (int i = 0; i < s.steps().size(); i++) index.add(i);
        int rows = Math.max(3, Math.min(8, index.size()));
        add(new ListBox<>(f.x, f.y, f.w, rows * 14 + 2, "steps" + id, index, 14, (u, i, rx, ry, rw, hovered) -> {
            if (i >= s.steps().size()) return;
            Sequence.Step st = s.steps().get(i);
            u.text((i + 1) + ".", rx, ry + 3, Ui.FAINT);
            Marker m = app.workspace() == null ? null : app.workspace().marker(st.markerId());
            u.text(stepName(st, m), rx + 22, ry + 3, rw - 36, Ui.SOFT);
            if (m != null) u.icon("UI_LINK", rx + rw - 11, ry + 1, m.style().lineColor() | 0xFF000000);
        }).empty(t("sequences.no_steps")).selected(i -> i == step).onClick(c -> {
            step = c.item();
            menu.changed();
        }).onReorder((from, to) -> {
            step = to;
            change("reorder", id, v -> {
                List<Sequence.Step> l = new ArrayList<>(v.steps());
                l.add(to, l.remove((int) from));
                return v.withSteps(l);
            });
        }).tip(t("sequences.reorder")));
        f.y += rows * 14 + 5;
        f.buttons(f.button("UI_PLUS", t("sequences.add_step"), () -> menu.open(new Modal.Prompt(menu, t("sequences.add_step"), "", Text.LINE, t("add"), text -> {
                    int at = step < 0 ? ws().sequence(id).steps().size() : step + 1;
                    insert(id, at, List.of(new Sequence.Step(text, null)));
                    step = at;
                }))),
                f.button("UI_HASH", t("sequences.add_numbers"), () -> {
                    List<Sequence.Step> add = new ArrayList<>();
                    for (Marker m : Marking.numbered(ws(), ws().activeProfile().id(), ws().activeGroup() == null ? null : ws().activeGroup().id())) add.add(new Sequence.Step("", m.id()));
                    if (add.isEmpty()) menu.notice(t("sequences.no_numbers"));
                    else insert(id, ws().sequence(id).steps().size(), add);
                }).tip(t("sequences.add_numbers.tooltip")));
        if (step < 0) return;
        int at = step;
        Sequence.Step st = s.steps().get(at);
        f.heading(t("sequences.step", at + 1));
        f.field("step" + id + at, t("sequences.instruction"), st.text(), Text.LINE, v -> set(id, at, o -> new Sequence.Step(v, o.markerId())));
        Marker m = ws().marker(st.markerId());
        f.choose("link" + id, t("sequences.marker"), "UI_LINK", m == null ? t("none") : markerName(m), () -> {
            List<Marker> markers = new ArrayList<>(ws().markers());
            markers.sort(Comparator.comparing((Marker v) -> v.type() != MarkerType.NUMBER).thenComparingInt(Marker::number).thenComparing(Marker::created, Comparator.reverseOrder()));
            menu.open(new Modal.Choose<>(menu, t("sequences.marker"), markers, app.tr("chalkline.ui.markers.none", app.keyName(Action.MARK)), this::markerName, (u, v, rx, ry, rw, hovered) -> {
                markerIcon(u, v, rx, ry + 2);
                u.text(markerName(v), rx + 17, ry + 4, rw / 2 - 17, Ui.SOFT);
                u.text(place(v.x(), v.y(), v.z()), rx + rw / 2 + 4, ry + 4, rw / 2 - 4, u.muted());
            }, v -> set(id, at, o -> new Sequence.Step(o.text(), v.id()))));
        });
        List<Button> b = new ArrayList<>();
        if (m != null) b.add(f.button("UI_CLOSE", t("sequences.unlink"), () -> set(id, at, o -> new Sequence.Step(o.text(), null))));
        b.add(f.button("UI_TRASH", t("sequences.remove_step"), () -> change("sequence_step", id, v -> {
            List<Sequence.Step> l = new ArrayList<>(v.steps());
            if (at < l.size()) l.remove(at);
            return v.withSteps(l);
        })));
        f.buttons(b.toArray(new Button[0]));
    }

    private String stepName(Sequence.Step st, Marker m) {
        return !st.text().isEmpty() ? st.text() : m != null ? markerName(m) : t("sequences.empty_step");
    }

    private void insert(UUID id, int at, List<Sequence.Step> steps) {
        change("sequence_step", id, v -> {
            List<Sequence.Step> l = new ArrayList<>(v.steps());
            l.addAll(Math.min(at, l.size()), steps);
            return v.withSteps(l.size() > Sequence.MAX_STEPS ? l.subList(0, Sequence.MAX_STEPS) : l);
        });
    }

    private void set(UUID id, int at, UnaryOperator<Sequence.Step> op) {
        change("sequence_step", id, v -> {
            if (at >= v.steps().size()) return v;
            List<Sequence.Step> l = new ArrayList<>(v.steps());
            l.set(at, op.apply(l.get(at)));
            return v.withSteps(l);
        });
    }

    @Override
    protected void deletePressed() {
        Sequence s = ws() == null ? null : ws().sequence(selected);
        if (s == null) return;
        Edit e = Marking.delete("chalkline.edit.remove_sequence", ws(), List.of(s));
        if (e.changes().isEmpty()) menu.notice(t("unlock_first"));
        else menu.confirmDelete(s.steps().size(), t("delete_named", s.name()), t("sequences.delete_text", s.steps().size()), () -> app.apply(e));
    }
}
