package dev.ander507.chalkline.ui;

import dev.ander507.chalkline.app.Action;
import dev.ander507.chalkline.app.Marking;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.RouteStyle;
import dev.ander507.chalkline.model.Text;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

final class RoutesPage extends Page {
    private UUID selected;
    private int point = -1;

    RoutesPage(MenuView menu) {
        super(menu);
    }

    @Override
    protected void content() {
        List<Route> routes = new ArrayList<>(ws().routes());
        routes.sort(Comparator.comparingLong(Route::created).reversed());
        if (ws().route(selected) == null) selected = routes.isEmpty() ? null : routes.get(0).id();
        if (showList()) {
            int lw = listWidth();
            add(new ListBox<>(x, y, lw, h - 19, "routes", routes, 22, (u, r, rx, ry, rw, hovered) -> {
                boolean visible = app.workspace() != null && app.workspace().shown(r);
                u.icon("UI_ROUTES", rx, ry + 5, r.color() | 0xFF000000);
                u.text(r.name(), rx + 17, ry + 2, rw - 34, visible ? Ui.TEXT : Ui.FAINT);
                u.text(t("routes.summary", r.points().size(), length(r)), rx + 17, ry + 12, rw - 34, u.muted());
                u.icon(r.visible() ? "UI_EYE" : "UI_EYE_OFF", rx + rw - 11, ry + 5, hovered ? Ui.SOFT : Ui.FAINT);
            }).empty(t("routes.none", app.keyName(Action.MARK))).selected(r -> r.id().equals(selected)).onClick(c -> {
                if (c.fromRight() < 14) {
                    route("visibility", c.item().id(), r -> r.withVisible(!r.visible()));
                } else {
                    if (!c.item().id().equals(selected)) point = -1;
                    selected = c.item().id();
                    if (narrow() && c.fromRight() != lw) openDetails();
                }
                menu.changed();
            }).rowTip((r, right) -> right < 14 ? t("toggle_visible") : ""));
            String s = t("routes.new");
            add(new Button(x, y + h - Ui.ROW, Math.min(lw, Button.width(ui.c, "UI_PLUS", s)), "UI_PLUS", s, () -> {
                app.startRoute();
                if (app.recordingRoute() != null) app.platform().open(null);
            }).tip(t("routes.new.tooltip"))).id("newroute");
        }
        Form f = details("route" + selected);
        if (f == null) return;
        Route r = ws().route(selected);
        if (r == null) f.text(t("routes.help", app.keyName(Action.MARK)), Ui.FAINT);
        else form(f, r);
        endScroll();
    }

    private static long length(Route r) {
        double d = 0;
        for (int i = 0; i < r.segments(); i++) {
            Route.Point a = r.points().get(i), b = r.segmentEnd(i);
            d += Math.sqrt((a.x() - b.x()) * (a.x() - b.x()) + (a.y() - b.y()) * (a.y() - b.y()) + (a.z() - b.z()) * (a.z() - b.z()));
        }
        return Math.round(d);
    }

    private void form(Form f, Route r) {
        UUID id = r.id();
        boolean locked = ws().locked(r);
        f.heading(r.name());
        f.buttons(f.button("UI_EDIT", t("routes.continue"), () -> resume(id, -1)).enabled(!locked).tip(t("routes.continue.tooltip")),
                f.button("UI_REVERSE", t("routes.reverse"), () -> route("reverse", id, Route::reversed)).enabled(!locked),
                f.button("UI_COPY", t("duplicate"), () -> {
                    Route v = ws().route(id);
                    Route n = v.withParent(UUID.randomUUID(), v.profileId(), v.groupId(), v.dimension()).withName(t("copy_of", v.name())).withLocked(false);
                    app.apply(Edit.create("chalkline.edit.add_route", n));
                    selected = n.id();
                }),
                f.button(r.locked() ? "UI_UNLOCK" : "UI_LOCK", t(r.locked() ? "unlock" : "lock"), () -> route("lock", id, v -> v.withLocked(!v.locked()))),
                f.button("UI_TRASH", t("delete"), this::deletePressed).kind(Button.Kind.DANGER).enabled(!locked));
        f.field("name" + id, t("name"), r.name(), Text.NAME, s -> {
            if (!s.isBlank()) route("rename", id, v -> v.withName(s));
            menu.changed();
        });
        f.color("color" + id, t("color"), r.color(), c -> look(id, v -> v.withLook(c, v.thickness(), v.style(), v.animated(), v.numbered(), v.closed())));
        f.slider("thick" + id, t("routes.thickness"), 1, Route.MAX_THICKNESS, 1, r.thickness(), v -> Integer.toString((int) Math.round(v)),
                n -> look(id, v -> v.withLook(v.color(), (int) Math.round(n), v.style(), v.animated(), v.numbered(), v.closed())));
        f.toggle(t("visible"), r.visible(), b -> route("visibility", id, v -> v.withVisible(b)));
        f.cycle("style" + id, t("routes.style"), List.of(RouteStyle.values()), r.style(), s -> app.tr(s.key()), s -> look(id, v -> v.withLook(v.color(), v.thickness(), s, v.animated(), v.numbered(), v.closed())));
        if (r.style() == RouteStyle.CHEVRONS || r.style() == RouteStyle.ARROWS) {
            f.toggle(t("routes.animated"), r.animated(), b -> look(id, v -> v.withLook(v.color(), v.thickness(), v.style(), b, v.numbered(), v.closed())));
        }
        f.toggle(t("routes.numbered"), r.numbered(), b -> look(id, v -> v.withLook(v.color(), v.thickness(), v.style(), v.animated(), b, v.closed())));
        f.toggle(t("routes.loop"), r.closed(), b -> look(id, v -> v.withLook(v.color(), v.thickness(), v.style(), v.animated(), v.numbered(), b)));

        f.heading(t("routes.points", r.points().size()));
        point = Math.min(point, r.points().size() - 1);
        List<Integer> index = new ArrayList<>();
        for (int i = 0; i < r.points().size(); i++) index.add(i);
        int rows = Math.max(2, Math.min(6, index.size()));
        add(new ListBox<>(f.x, f.y, f.w, rows * 14 + 2, "points" + id, index, 14, (u, i, rx, ry, rw, hovered) -> {
            if (i >= r.points().size()) return;
            Route.Point p = r.points().get(i);
            u.text((i + 1) + ".", rx, ry + 3, Ui.FAINT);
            String pos = place((int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()));
            u.text(p.label().isEmpty() ? pos : p.label(), rx + 22, ry + 3, rw - 22, Ui.SOFT);
        }).selected(i -> i == point).onClick(c -> {
            point = c.item();
            menu.changed();
        }).onReorder((from, to) -> {
            point = to;
            route("route_point", id, v -> {
                List<Route.Point> l = new ArrayList<>(v.points());
                l.add(to, l.remove((int) from));
                return v.withPoints(l);
            });
        }));
        f.y += rows * 14 + 5;
        if (point < 0) {
            f.text(t("routes.pick_point"), Ui.FAINT);
            return;
        }
        int at = point;
        Route.Point p = r.points().get(at);
        f.field("plabel" + id + at, t("label"), p.label(), Text.LABEL, s -> route("text", id, v -> {
            if (at >= v.points().size()) return v;
            List<Route.Point> l = new ArrayList<>(v.points());
            Route.Point o = l.get(at);
            l.set(at, new Route.Point(o.x(), o.y(), o.z(), s));
            return v.withPoints(l);
        }));
        f.buttons(f.button("UI_PLUS", t("routes.insert"), () -> resume(id, at + 1)).enabled(!locked).tip(t("routes.insert.tooltip")),
                f.button("UI_TRASH", t("routes.remove_point"), () -> route("route_point", id, v -> at < v.points().size() ? v.withoutPoint(at) : v)).enabled(!locked));
    }

    private void look(UUID id, java.util.function.UnaryOperator<Route> op) {
        route("style", id, op);
    }

    private void resume(UUID id, int insert) {
        app.continueRoute(ws().route(id), insert);
        app.platform().open(null);
    }

    @Override
    protected void deletePressed() {
        Route r = ws() == null ? null : ws().route(selected);
        if (r == null) return;
        Edit e = Marking.delete("chalkline.edit.remove_route", ws(), List.of(r));
        if (e.changes().isEmpty()) {
            menu.notice(t("unlock_first"));
            return;
        }
        menu.confirmDelete(r.points().size(), t("delete_named", r.name()), t("routes.delete_text", r.points().size()), () -> app.apply(e));
    }
}
