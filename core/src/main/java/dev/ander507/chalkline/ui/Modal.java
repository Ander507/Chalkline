package dev.ander507.chalkline.ui;

/** A dialog on top of the menu. Escape or a click outside closes it without doing anything. */
abstract class Modal extends Pane {
    final String title;
    final int wantW, wantH;

    Modal(MenuView menu, String title, int wantW, int wantH) {
        super(menu);
        this.title = title;
        this.wantW = wantW;
        this.wantH = wantH;
    }

    void close() {
        menu.close(this);
    }

    /** Confirm and cancel at the bottom right. */
    protected void footer(String confirm, Button.Kind kind, boolean enabled, Runnable action) {
        int by = y + h - Ui.ROW - 6;
        int cw = Button.width(ui.c, null, confirm);
        String cancel = t("cancel");
        int kw = Button.width(ui.c, null, cancel);
        add(new Button(x + w - 6 - cw, by, cw, null, confirm, () -> {
            close();
            action.run();
        }).kind(kind)).id("confirm").enabled(enabled);
        add(new Button(x + w - 9 - cw - kw, by, kw, null, cancel, this::close)).id("cancel");
    }

    /** Asks before something that is hard to take back. */
    static final class Confirm extends Modal {
        private final String text;
        private final String action;
        private final boolean danger;
        private final Runnable run;

        Confirm(MenuView menu, String title, String text, String action, boolean danger, Runnable run) {
            super(menu, title, 260, 48 + Ui.wrap(menu.ui.c, text, 248).size() * 10 + 12);
            this.text = text;
            this.action = action;
            this.danger = danger;
            this.run = run;
        }

        @Override
        protected void build() {
            paragraph(text, x + 6, y + 22, w - 12, Ui.SOFT);
            footer(action, danger ? Button.Kind.DANGER : Button.Kind.PRIMARY, true, run);
        }
    }

    /** Asks for one line of text. */
    static final class Prompt extends Modal {
        private final int max;
        private final String action;
        private final java.util.function.Consumer<String> done;
        private String value;

        Prompt(MenuView menu, String title, String value, int max, String action, java.util.function.Consumer<String> done) {
            super(menu, title, 240, 68);
            this.value = value;
            this.max = max;
            this.action = action;
            this.done = done;
        }

        @Override
        protected void build() {
            Field f = add(new Field(x + 6, y + 23, w - 12, "prompt", value, max, clipboard()).onChange(s -> value = s));
            if (focus == null) focus = f;
            footer(action, Button.Kind.PRIMARY, true, this::accept);
        }

        private void accept() {
            if (!value.isBlank()) done.accept(value.trim());
        }

        @Override
        boolean key(Key key, boolean shift, boolean ctrl) {
            if (key == Key.ENTER && focus != null && focus.textInput()) {
                close();
                accept();
                return true;
            }
            return super.key(key, shift, ctrl);
        }
    }

    /** Picks one entry from a searchable list. */
    static final class Choose<T> extends Modal {
        private final java.util.List<T> items;
        private final java.util.function.Function<T, String> name;
        private final ListBox.RowRenderer<T> row;
        private final java.util.function.Consumer<T> done;
        private final String empty;
        private String search = "";

        Choose(MenuView menu, String title, java.util.List<T> items, String empty, java.util.function.Function<T, String> name,
               ListBox.RowRenderer<T> row, java.util.function.Consumer<T> done) {
            super(menu, title, 240, 200);
            this.items = items;
            this.name = name;
            this.row = row;
            this.done = done;
            this.empty = empty;
        }

        @Override
        protected void build() {
            int top = y + 22;
            if (items.size() > 8) {
                add(new Field(x + 6, top, w - 12, "search", search, 64, clipboard()).hint(t("search")).onChange(s -> {
                    search = s;
                    menu.changed();
                }));
                top += Ui.ROW + 3;
            }
            String q = search.toLowerCase(java.util.Locale.ROOT);
            java.util.List<T> shown = items.stream().filter(i -> name.apply(i).toLowerCase(java.util.Locale.ROOT).contains(q)).toList();
            add(new ListBox<>(x + 6, top, w - 12, y + h - 6 - top, "choose", shown, 16, row).empty(empty).onClick(c -> {
                if (c.fromRight() == w - 12 && !c.twice()) return; // Moving through the list with the keyboard
                close();
                done.accept(c.item());
            }));
        }
    }
}
