package dev.ander507.chalkline.ui;

final class AboutPage extends Page {
    AboutPage(MenuView menu) {
        super(menu);
    }

    @Override
    boolean needsWorld() {
        return false;
    }

    @Override
    protected void content() {
        beginScroll("about", x, y, w, h);
        Form f = new Form(this, x + 1, y + 1, w - 8);
        f.heading("Chalkline " + app.platform().modVersion());
        f.text("Mark. Plan. Execute.", Ui.SOFT);
        f.text(t("about.running", app.platform().loaderName(), app.platform().minecraftVersion()), ui.muted());
        f.text(t("about.by"), ui.muted());
        f.buttons(link(f, "about.website", "https://ander507.dev"), link(f, "about.docs", HelpPage.DOCS),
                link(f, "about.source", "https://github.com/Ander507/Chalkline"), link(f, "about.issues", "https://github.com/Ander507/Chalkline/issues"));
        f.heading(t("about.privacy"));
        f.text(t("about.privacy_text"), Ui.SOFT);
        f.heading(t("about.credits"));
        f.text(t("about.credits_text"), Ui.SOFT);
        endScroll();
    }

    private Button link(Form f, String key, String url) {
        return f.button("UI_LINK", t(key), () -> app.platform().openLink(url, menu)).tip(url);
    }
}
