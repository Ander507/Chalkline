package dev.ander507.chalkline.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** A path made of points the player clicked one by one. */
public record Route(UUID id, UUID profileId, UUID groupId, String dimension, String name, List<Point> points, int color,
                    int thickness, RouteStyle style, boolean animated, boolean numbered, boolean closed, boolean visible,
                    boolean locked, long created) implements Entity {
    public static final int MAX_POINTS = 2000;
    public static final int MAX_THICKNESS = 4;

    /** Absolute world position, already lifted slightly off the clicked surface. */
    public record Point(double x, double y, double z, String label) {
        public Point {
            label = Text.line(label, Text.LABEL);
        }
    }

    public Route {
        name = Text.line(name, Text.NAME);
        points = List.copyOf(points);
        if (style == null) style = RouteStyle.LINE;
        thickness = Math.max(1, Math.min(MAX_THICKNESS, thickness));
    }

    /** Number of drawn segments, counting the closing one of a loop. */
    public int segments() {
        int n = points.size();
        return n < 2 ? 0 : closed && n > 2 ? n : n - 1;
    }

    public Point segmentEnd(int segment) {
        return points.get((segment + 1) % points.size());
    }

    public Route withPoints(List<Point> v) {
        return new Route(id, profileId, groupId, dimension, name, v, color, thickness, style, animated, numbered, closed, visible, locked, created);
    }

    public Route withPoint(int index, Point p) {
        List<Point> list = new ArrayList<>(points);
        list.add(Math.max(0, Math.min(index, list.size())), p);
        return withPoints(list);
    }

    public Route withoutPoint(int index) {
        List<Point> list = new ArrayList<>(points);
        list.remove(index);
        return withPoints(list);
    }

    public Route reversed() {
        List<Point> list = new ArrayList<>(points);
        Collections.reverse(list);
        return withPoints(list);
    }

    public Route withName(String v) {
        return new Route(id, profileId, groupId, dimension, v, points, color, thickness, style, animated, numbered, closed, visible, locked, created);
    }

    public Route withLook(int color, int thickness, RouteStyle style, boolean animated, boolean numbered, boolean closed) {
        return new Route(id, profileId, groupId, dimension, name, points, color, thickness, style, animated, numbered, closed, visible, locked, created);
    }

    public Route withVisible(boolean v) {
        return new Route(id, profileId, groupId, dimension, name, points, color, thickness, style, animated, numbered, closed, v, locked, created);
    }

    public Route withLocked(boolean v) {
        return new Route(id, profileId, groupId, dimension, name, points, color, thickness, style, animated, numbered, closed, visible, v, created);
    }

    public Route withGroup(UUID v) {
        return new Route(id, profileId, v, dimension, name, points, color, thickness, style, animated, numbered, closed, visible, locked, created);
    }

    public Route withParent(UUID id, UUID profileId, UUID groupId, String dimension) {
        return new Route(id, profileId, groupId, dimension, name, points, color, thickness, style, animated, numbered, closed, visible, locked, created);
    }
}
