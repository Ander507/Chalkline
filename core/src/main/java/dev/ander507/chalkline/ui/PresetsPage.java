package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Chalkline;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Preset;
import dev.ander507.chalkline.model.Text;
import dev.ander507.chalkline.store.Palettes;
import dev.ander507.chalkline.store.Presets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Marker presets, which of them are on the wheel, and colour palettes. */
final class PresetsPage extends Page {
    private UUID selected;
    private boolean palettes;
    private String palette;

    PresetsPage(MenuView menu) {
        super(menu);
    }

    @Override
    boolean needsWorld() {
        return false;
    }

    static String paletteName(Chalkline app, Palettes.Palette p) {
        return p.name().startsWith("@") ? app.tr(p.name().substring(1)) : p.name();
    }

    @Override
    protected void content() {
        int lw = listWidth();
        if (showList()) {
            int half = (lw - 3) / 2;
            add(new Button(x, y, half, null, t("presets.tab"), () -> tab(false)).on(!palettes)).id("tab1");
            add(new Button(x + half + 3, y, lw - half - 3, null, t("palettes.tab"), () -> tab(true)).on(palettes)).id("tab2");
        }
        if (palettes) palettes(lw);
        else presets(lw);
    }

    private void tab(boolean p) {
        palettes = p;
        menu.changed();
    }

    // ---- Presets ----

    private void presets(int lw) {
        List<Preset> all = app.presets().all();
        if (app.presets().find(selected) == null) selected = app.presets().find(app.tool().id()) != null ? app.tool().id() : all.isEmpty() ? null : all.get(0).id();
        if (showList()) {
            add(new ListBox<>(x, y + 19, lw, h - 38, "presets", all, 18, (u, p, rx, ry, rw, hovered) -> {
                styleIcon(u, p.type(), p.style(), rx, ry + 3);
                u.text(app.presetName(p), rx + 18, ry + 5, rw - 34, Ui.TEXT);
                int slot = app.presets().wheel().indexOf(p.id());
                if (slot >= 0) u.text(Integer.toString(slot + 1), rx + rw - 12, ry + 5, u.muted());
            }).selected(p -> p.id().equals(selected)).onClick(c -> {
                selected = c.item().id();
                if (c.twice()) use(c.item());
                else if (narrow() && c.fromRight() != lw) openDetails();
                menu.changed();
            }).onReorder((from, to) -> {
                app.presets().move(all.get(from).id(), to);
                menu.changed();
            }).rowTip((p, right) -> right < 16 && app.presets().wheel().contains(p.id()) ? t("presets.slot") : ""));
            String n = t("presets.new");
            int bw = Button.width(ui.c, "UI_PLUS", n);
            add(new Button(x, y + h - Ui.ROW, bw, "UI_PLUS", n, () -> {
                // Starts from the current tool, so a picked style becomes a preset in one step
                Preset p = app.tool().withId(UUID.randomUUID()).withName(t("presets.new_name"));
                app.presets().add(p);
                selected = p.id();
                openDetails();
                menu.changed();
            }).tip(t("presets.new.tooltip"))).id("newpreset");
            add(Button.icon(x + lw - Ui.ROW, y + h - Ui.ROW, "UI_UNDO", t("presets.reset"), () -> menu.open(new Modal.Confirm(menu, t("presets.reset"), t("presets.reset_text"), t("reset"), true, () -> {
                app.presets().resetDefaults();
                menu.changed();
            }))));
        }
        Form f = details("preset" + selected);
        if (f == null) return;
        Preset p = app.presets().find(selected);
        if (p != null) form(f, p);
        endScroll();
    }

    private void use(Preset p) {
        app.select(p);
        menu.notice(t("presets.using", app.presetName(p)));
    }

    private void change(UUID id, UnaryOperator<Preset> op) {
        Preset p = app.presets().find(id);
        if (p == null) return;
        Preset n = op.apply(p);
        app.presets().update(n);
        if (app.tool().id().equals(id)) app.select(n);
        menu.changed();
    }

    private void form(Form f, Preset p) {
        UUID id = p.id();
        f.heading(app.presetName(p));
        boolean active = app.tool().id().equals(id);
        f.buttons(f.button("UI_EDIT", t(active ? "presets.in_use" : "presets.use"), () -> {
                    use(app.presets().find(id));
                    menu.changed();
                }).kind(active ? Button.Kind.NORMAL : Button.Kind.PRIMARY).enabled(!active),
                f.button("UI_COPY", t("duplicate"), () -> {
                    Preset n = p.withId(UUID.randomUUID()).withName(t("copy_of", app.presetName(p)));
                    app.presets().add(n);
                    selected = n.id();
                    menu.changed();
                }),
                f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER).enabled(app.presets().all().size() > 1));
        f.field("name" + id, t("name"), app.presetName(p), Text.NAME, s -> {
            // Typing the same name keeps a built-in preset translatable; '@' marks those and is not for users
            String clean = s.replaceFirst("^@+", "").trim();
            if (!clean.isEmpty() && !clean.equals(app.presetName(p))) change(id, v -> v.withName(clean));
            menu.changed();
        });
        List<UUID> wheel = app.presets().wheel();
        boolean on = wheel.contains(id);
        f.toggle(t("presets.on_wheel"), on, v -> {
            List<UUID> l = new ArrayList<>(wheel);
            l.remove(id);
            if (v && l.size() >= Presets.MAX_WHEEL) menu.notice(t("presets.wheel_full", Presets.MAX_WHEEL));
            else if (v) l.add(id);
            app.presets().setWheel(l);
            menu.changed();
        });
        if (on) {
            int slot = wheel.indexOf(id);
            f.slider("slot" + id, t("presets.position"), 1, Math.max(2, wheel.size()), 1, slot + 1, v -> Integer.toString((int) Math.round(v)), v -> {
                List<UUID> l = new ArrayList<>(app.presets().wheel());
                l.remove(id);
                l.add(Math.min(l.size(), (int) Math.round(v) - 1), id);
                app.presets().setWheel(l);
                menu.changed();
            });
            if (slot < 5) f.text(t("presets.key", app.keyName(Action.values()[Action.PRESET_1.ordinal() + slot])), ui.muted());
            if (slot >= app.settings().wheelSlots.get()) f.text(t("presets.beyond", app.settings().wheelSlots.get()), Ui.FAINT);
        }
        f.cycle("ptype" + id, t("type"), List.of(MarkerType.values()), p.type(), v -> app.tr(v.key()), v -> change(id, o -> o.withType(v)));
        f.field("label" + id, t("label"), p.label(), Text.LABEL, s -> change(id, v -> v.withLabel(s)));
        List<Integer> times = new ArrayList<>(EXPIRY_CHOICES);
        if (!times.contains(p.expirySeconds())) times.add(p.expirySeconds());
        f.cycle("time" + id, t("expiry"), times, p.expirySeconds(), this::expiryName, v -> change(id, o -> o.withExpiry(v)));
        f.number("minutes" + id, t("expiry.minutes"), Math.max(0, p.expirySeconds()) / 60, 0, Expiry.MAX_SECONDS / 60, v -> change(id, o -> o.withExpiry(v * 60)));
        f.heading(t("style"));
        styleForm(f, "style" + id, p.type(), p.style(), op -> change(id, v -> v.withStyle(op.apply(v.style()))));
    }

    @Override
    protected void deletePressed() {
        if (palettes) return;
        Preset p = app.presets().find(selected);
        if (p == null || app.presets().all().size() < 2) return;
        menu.open(new Modal.Confirm(menu, t("delete_named", app.presetName(p)), t("presets.delete_text"), t("delete"), true, () -> {
            app.presets().remove(p.id());
            if (app.tool().id().equals(p.id())) app.select(app.presets().all().get(0));
            menu.changed();
        }));
    }

    // ---- Palettes ----

    private void palettes(int lw) {
        List<Palettes.Palette> all = app.palettes().all();
        if (palette == null || app.palettes().find(palette) == null) palette = all.get(0).name();
        if (showList()) {
            add(new ListBox<>(x, y + 19, lw, h - 38, "palettes", all, 24, (u, p, rx, ry, rw, hovered) -> {
                u.text(paletteName(app, p), rx, ry + 3, rw, Ui.TEXT);
                int n = Math.min(p.colors().size(), rw / 9);
                for (int i = 0; i < n; i++) u.c.fill(rx + i * 9, ry + 14, rx + i * 9 + 8, ry + 20, p.colors().get(i).argb());
            }).selected(p -> p.name().equals(palette)).onClick(c -> {
                palette = c.item().name();
                if (narrow() && c.fromRight() != lw) openDetails();
                menu.changed();
            }));
            String n = t("palettes.new");
            add(new Button(x, y + h - Ui.ROW, Math.min(lw, Button.width(ui.c, "UI_PLUS", n)), "UI_PLUS", n, () -> menu.open(new Modal.Prompt(menu, n, "", Text.NAME, t("create"), name -> {
                String clean = name.replaceFirst("^@+", "").trim();
                if (clean.isEmpty() || !app.palettes().add(new Palettes.Palette(clean, List.of()))) menu.notice(t("name_taken"));
                else palette = clean;
                menu.changed();
            })))).id("newpalette");
        }
        Form f = details("palette" + palette);
        if (f == null) return;
        Palettes.Palette p = app.palettes().find(palette);
        String name = p.name();
        boolean own = !app.palettes().builtIn(name);
        f.heading(paletteName(app, p));
        if (!own) f.text(t("palettes.built_in"), ui.muted());
        f.buttons(f.button("UI_COPY", t("duplicate"), () -> {
                    String copy = t("copy_of", paletteName(app, p));
                    List<Palettes.NamedColor> colors = new ArrayList<>();
                    for (Palettes.NamedColor c : p.colors()) colors.add(new Palettes.NamedColor(colorName(c), c.argb()));
                    if (app.palettes().add(new Palettes.Palette(copy, colors))) palette = copy;
                    else menu.notice(t("name_taken"));
                    menu.changed();
                }),
                f.button("UI_TRASH", t("delete"), () -> menu.open(new Modal.Confirm(menu, t("delete_named", name), t("palettes.delete_text"), t("delete"), true, () -> {
                    app.palettes().remove(name);
                    menu.changed();
                }))).kind(Button.Kind.DANGER).enabled(own));
        if (own) {
            f.field("pname" + name, t("name"), name, Text.NAME, s -> {
                String clean = s.replaceFirst("^@+", "").trim();
                if (!clean.isEmpty() && app.palettes().rename(name, clean)) palette = clean;
                else menu.notice(t("name_taken"));
                menu.changed();
            });
        }
        for (int i = 0; i < p.colors().size(); i++) {
            Palettes.NamedColor c = p.colors().get(i);
            int at = i;
            if (!own) {
                int ry = f.y;
                add(new Custom(f.x, ry, f.w, 12, (u, px, py, pw, ph) -> {
                    u.swatch(px, py, 18, 10, c.argb());
                    u.text(colorName(c), px + 24, py + 1, pw - 24, Ui.SOFT);
                }));
                f.y += 14;
                continue;
            }
            add(new Form.ColorButton(f.x, f.y, 76, c.argb(), () -> menu.open(new ColorPicker(menu, t("color"), c.argb(), v -> recolor(name, l -> l.set(at, new Palettes.NamedColor(c.name(), v))))))).id("pc" + i);
            add(new Field(f.x + 79, f.y, f.w - 79 - 19, "pn" + name + i, colorName(c), Text.NAME, clipboard()).hint(t("name"))
                    .onCommit(s -> recolor(name, l -> l.set(at, new Palettes.NamedColor(s.replaceFirst("^@+", ""), l.get(at).argb())))));
            add(new Button(f.x + f.w - 16, f.y, 16, "UI_CLOSE", "", () -> recolor(name, l -> l.remove(at))).kind(Button.Kind.GHOST).tip(t("delete"))).id("pd" + i);
            f.y += 19;
        }
        if (own && p.colors().size() < Palettes.MAX_COLORS) {
            f.buttons(f.button("UI_PLUS", t("palettes.add_color"), () -> menu.open(new ColorPicker(menu, t("palettes.add_color"), 0xFF22D3EE, v -> { }) {
                @Override
                void picked(int argb) {
                    recolor(name, l -> l.add(new Palettes.NamedColor("", argb)));
                }
            })));
        }
        endScroll();
    }

    private String colorName(Palettes.NamedColor c) {
        return c.name().startsWith("@") ? app.tr(c.name().substring(1)) : c.name();
    }

    private void recolor(String name, java.util.function.Consumer<List<Palettes.NamedColor>> op) {
        Palettes.Palette p = app.palettes().find(name);
        if (p == null || app.palettes().builtIn(name)) return;
        List<Palettes.NamedColor> l = new ArrayList<>(p.colors());
        op.accept(l);
        app.palettes().replace(name, new Palettes.Palette(name, l));
        menu.changed();
    }
}
