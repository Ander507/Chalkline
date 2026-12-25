package dev.ander507.chalkline.ui;

import java.util.ArrayList;
import java.util.List;

/** A part of a pane that scrolls. Its widgets stay in the pane's flat list, so keyboard focus needs no special case. */
final class Area {
    final String id;
    final int x, y, w, h;
    final List<Widget> children = new ArrayList<>();
    double scroll;
    int content;

    Area(String id, int x, int y, int w, int h) {
        this.id = id;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    void add(Widget widget) {
        widget.area = this;
        widget.baseY = widget.y;
        children.add(widget);
        content = Math.max(content, widget.y + widget.h - y + 3);
    }

    boolean contains(double mx, double my) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    boolean scrollBy(double d) {
        double before = scroll;
        scrollTo(scroll + d);
        return scroll != before;
    }

    void scrollTo(double v) {
        scroll = Math.max(0, Math.min(Math.max(0, content - h), v));
        for (Widget c : children) c.y = c.baseY - (int) Math.round(scroll);
    }

    void reveal(Widget c) {
        if (c.y < y + 2) scrollTo(c.baseY - y - 4);
        else if (c.y + c.h > y + h - 2) scrollTo(c.baseY + c.h - y - h + 4);
    }
}
