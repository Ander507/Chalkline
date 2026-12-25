package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Hit;
import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.model.Note;
import dev.ander507.chalkline.model.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Notes about places in this world, each with an optional position. */
final class NotesPage extends Page {
    private UUID selected;
    private String search = "";

    NotesPage(MenuView menu) {
        super(menu);
    }

    @Override
    protected void content() {
        String q = search.trim().toLowerCase(java.util.Locale.ROOT);
        List<Note> notes = new ArrayList<>(ws().notes());
        notes.removeIf(n -> !(n.title() + "\n" + n.body()).toLowerCase(java.util.Locale.ROOT).contains(q));
        notes.sort(Comparator.comparingLong(Note::modified).reversed());
        if (ws().note(selected) == null) selected = notes.isEmpty() ? null : notes.get(0).id();
        if (showList()) {
            int lw = listWidth();
            add(new Field(x, y, lw, "search", search, 64, clipboard()).hint(t("search")).onChange(s -> {
                search = s;
                menu.changed();
            }));
            add(new ListBox<>(x, y + 19, lw, h - 38, "notes", notes, 22, (u, n, rx, ry, rw, hovered) -> {
                u.text(n.title(), rx, ry + 2, rw, Ui.TEXT);
                u.text(n.dimension().isEmpty() ? n.body().replace('\n', ' ') : place(n.x(), n.y(), n.z()) + "  " + shortDimension(n.dimension()), rx, ry + 12, rw, u.muted());
            }).empty(t(q.isEmpty() ? "notes.none" : "no_match")).selected(n -> n.id().equals(selected)).onClick(c -> {
                selected = c.item().id();
                if (narrow() && c.fromRight() != lw) openDetails();
                menu.changed();
            }));
            String s = t("notes.new");
            add(new Button(x, y + h - Ui.ROW, Math.min(lw, Button.width(ui.c, "UI_PLUS", s)), "UI_PLUS", s, () -> menu.open(new Modal.Prompt(menu, s, "", Text.NAME, t("create"), title -> {
                Hit at = app.platform().playerPosition();
                long now = System.currentTimeMillis();
                Note n = new Note(UUID.randomUUID(), title, "", at == null ? "" : at.dimension(), at == null ? 0 : at.x(), at == null ? 0 : at.y(), at == null ? 0 : at.z(), now, now);
                app.apply(Edit.create("chalkline.edit.add_note", n));
                selected = n.id();
                search = "";
                openDetails();
            })))).id("newnote");
        }
        Form f = details("note" + selected);
        if (f == null) return;
        Note n = ws().note(selected);
        if (n == null) f.text(t("notes.help"), Ui.FAINT);
        else form(f, n);
        endScroll();
    }

    private void change(UUID id, UnaryOperator<Note> op) {
        Note n = ws() == null ? null : ws().note(id);
        if (n != null) app.apply(Edit.update("chalkline.edit.note", n, op.apply(n)));
    }

    private void form(Form f, Note n) {
        UUID id = n.id();
        f.heading(n.title());
        f.field("title" + id, t("title"), n.title(), Text.NAME, s -> {
            if (!s.isBlank()) change(id, v -> v.withText(s, v.body(), System.currentTimeMillis()));
            menu.changed();
        });
        f.area("body" + id, t("notes.body"), n.body(), Text.BODY, Math.max(60, h - 110), s -> change(id, v -> v.withText(v.title(), s, System.currentTimeMillis())));
        boolean placed = !n.dimension().isEmpty();
        f.text(placed ? place(n.x(), n.y(), n.z()) + "  " + shortDimension(n.dimension()) : t("notes.no_position"), Ui.SOFT);
        List<Button> b = new ArrayList<>();
        b.add(f.button("UI_TARGET", t("notes.here"), () -> {
            Hit at = app.platform().playerPosition();
            if (at != null) change(id, v -> v.withPosition(at.dimension(), at.x(), at.y(), at.z(), System.currentTimeMillis()));
        }));
        if (placed && !app.settings().hideCoordinates.get()) b.add(f.button("UI_COPY", t("copy_coordinates"), () -> {
            app.platform().setClipboard(n.x() + " " + n.y() + " " + n.z());
            menu.notice(t("copied"));
        }));
        if (placed) b.add(f.button("UI_CLOSE", t("notes.clear_position"), () -> change(id, v -> v.withPosition("", 0, 0, 0, System.currentTimeMillis()))));
        b.add(f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER));
        f.buttons(b.toArray(new Button[0]));
    }

    @Override
    protected void deletePressed() {
        Note n = ws() == null ? null : ws().note(selected);
        if (n != null) app.apply(new Edit("chalkline.edit.remove_note", List.of(new Change(n, null))));
    }
}
