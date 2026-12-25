package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Action;

final class HelpPage extends Page {
    static final String DOCS = "https://ander507.dev/docs/chalkline/";

    HelpPage(MenuView menu) {
        super(menu);
    }

    @Override
    boolean needsWorld() {
        return false;
    }

    @Override
    protected void content() {
        beginScroll("help", x, y, w, h);
        Form f = new Form(this, x + 1, y + 1, w - 8);
        f.heading(t("help.start"));
        for (int i = 1; i <= 5; i++) f.text(i + ". " + t("help.step" + i, app.keyName(i == 2 ? Action.WHEEL : i == 5 ? Action.MENU : Action.MARK)), Ui.SOFT);
        f.heading(t("help.keys"));
        f.buttons(f.button("UI_EDIT", t("help.change_keys"), () -> app.platform().openControls(menu)),
                f.button("UI_LINK", t("help.docs"), () -> app.platform().openLink(DOCS, menu)));
        for (Action a : Action.values()) {
            String key = app.platform().keyName(a);
            label(app.tr(a.key()), f.x, f.y, f.w * 2 / 3 - 4, key.isEmpty() ? ui.muted() : Ui.SOFT);
            label(app.keyName(a), f.x + f.w * 2 / 3, f.y, f.w / 3, key.isEmpty() ? Ui.FAINT : Ui.CYAN);
            f.y += 11;
        }
        f.heading(t("help.fair"));
        f.text(t("help.fair_text"), Ui.SOFT);
        endScroll();
    }
}
