package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.store.Settings;

/** Built from the settings' own list, so an option cannot exist without a control. */
final class SettingsPage extends Page {
    private Settings.Category category = Settings.Category.GENERAL;

    SettingsPage(MenuView menu) {
        super(menu);
    }

    @Override
    boolean needsWorld() {
        return false;
    }

    @Override
    protected void content() {
        Settings.Category[] all = Settings.Category.values();
        int tx = x, ty = y;
        for (Settings.Category c : all) {
            String s = t("settings." + key(c));
            int bw = Button.width(ui.c, null, s);
            if (tx + bw > x + w) {
                tx = x;
                ty += Ui.ROW + 3;
            }
            add(new Button(tx, ty, bw, null, s, () -> {
                category = c;
                menu.changed();
            }).on(c == category)).id("tab" + c);
            tx += bw + 3;
        }
        int top = ty + Ui.ROW + 5, bottom = y + h - Ui.ROW - 4;
        beginScroll("settings" + category, x, top, w, bottom - top);
        int ry = top + 1, cw = Math.min(130, (w - 10) * 2 / 5);
        for (Settings.Option<?> o : app.settings().all()) {
            if (o.category != category) continue;
            row(o, ry, cw);
            ry += Ui.ROW + 4;
        }
        endScroll();
        String r = t("settings.reset", t("settings." + key(category)));
        add(new Button(x, y + h - Ui.ROW, Button.width(ui.c, "UI_UNDO", r), "UI_UNDO", r, () -> menu.open(new Modal.Confirm(menu, r, t("settings.reset_text"), t("reset"), true, () -> {
            for (Settings.Option<?> o : app.settings().all()) if (o.category == category) o.reset();
            saved();
        })))).id("reset");
        label(t("settings.saved"), x + Button.width(ui.c, "UI_UNDO", r) + 6, y + h - 12, w - Button.width(ui.c, "UI_UNDO", r) - 6, Ui.FAINT);
    }

    private void saved() {
        app.settingsChanged();
        menu.restyle();
        menu.changed();
    }

    private <T> void set(Settings.Option<T> o, T value) {
        o.set(value);
        saved();
    }

    private void row(Settings.Option<?> option, int ry, int cw) {
        int cx = x + w - 8 - cw;
        String tip = app.tr(option.tooltipKey());
        add(new Custom(x, ry, cx - x - 4, Ui.ROW, (u, px, py, pw, ph) -> u.text(app.tr(option.translationKey()), px + 2, py + 4, pw - 2, option.isDefault() ? Ui.SOFT : Ui.TEXT))).tip(tip);
        Widget control;
        if (option instanceof Settings.Bool b) {
            control = new Cycle<>(cx, ry, cw, java.util.List.of(true, false), b.get(), v -> t(v ? "on" : "off"), v -> set(b, v));
        } else if (option instanceof Settings.Int i) {
            control = new Slider(cx, ry, cw, i.min, i.max, i.step, i.get(), v -> Long.toString(Math.round(v)), v -> set(i, (int) Math.round(v)));
        } else if (option instanceof Settings.Dbl d) {
            control = new Slider(cx, ry, cw, d.min, d.max, d.step, d.get(), v -> Math.round(v * 100) + "%", v -> set(d, v));
        } else {
            control = choice((Settings.Choice<?>) option, cx, ry, cw);
        }
        add(control).id("option" + option.key).tip(tip);
    }

    private <E extends Enum<E>> Widget choice(Settings.Choice<E> c, int cx, int ry, int cw) {
        return new Cycle<>(cx, ry, cw, c.values(), c.get(), v -> app.tr(c.translationKey() + "." + key(v)), v -> set(c, v));
    }
}
