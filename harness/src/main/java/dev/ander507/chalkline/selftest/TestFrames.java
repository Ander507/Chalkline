package dev.ander507.chalkline.selftest;

import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.geom.MarkerMesher;
import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.mc.FrameSource;
import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.RouteStyle;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Test-only source of geometry: a workspace made here instead of the one the mod would load. */
final class TestFrames implements FrameSource {
    private static final Scene.Options OPTIONS = new Scene.Options(true, false, 1f, 0.42f, true, 96, 0.75, 1.0, true, 1f, true, 64, 1f, false, false);
    private String dimension = "minecraft:overworld";

    private final Workspace workspace = new Workspace();
    private final Scene scene = new Scene();
    private final Profile profile = Profile.create("Test", 0xFF22C55E, 0, 0);

    /** Frame times in nanoseconds, while not null. */
    long[] times;
    int timed;
    private long last;
    private final List<Change> batch = new ArrayList<>();

    TestFrames(String dimension) {
        this();
        this.dimension = dimension;
    }

    /** Collects a mark; {@link #flush} applies them all at once. Styles are given by name, so older renderers can be compared. */
    void mark(MarkerType type, int x, int y, int z, Face face, String style, Symbol symbol, int rgb, int number) {
        float px = face == Face.EAST ? 1 : 0.5f, py = face == Face.UP ? 1 : 0.5f, pz = face == Face.SOUTH ? 1 : 0.5f;
        batch.add(new Change(null, new Marker(UUID.randomUUID(), profile.id(), null, type, dimension, x, y, z, face, px, py, pz, Box.FULL, 0,
                Style.of(Outline.valueOf(style), symbol, rgb), "", "", number, true, false, batch.size(), Expiry.NEVER)));
    }

    void route(String style, int rgb, double... xyz) {
        List<Route.Point> points = new ArrayList<>();
        for (int i = 0; i < xyz.length; i += 3) points.add(new Route.Point(xyz[i], xyz[i + 1], xyz[i + 2], ""));
        batch.add(new Change(null, new Route(UUID.randomUUID(), profile.id(), null, dimension, "", points, 0xFF000000 | rgb, 2,
                RouteStyle.valueOf(style), false, false, false, true, false, 0)));
    }

    void flush() {
        workspace.apply(new Edit("test", batch));
        batch.clear();
    }

    TestFrames() {
        workspace.apply(Edit.create("test", profile));
    }

    void marker(MarkerType type, int x, int y, int z, Face face, Box box, int rgb, Symbol symbol, String label, int number) {
        Style style = Style.of(Outline.CONTOUR, symbol, rgb);
        workspace.apply(Edit.create("test", new Marker(UUID.randomUUID(), profile.id(), null, type, dimension, x, y, z, face,
                0.5f, 1f, 0.5f, box, 0, style, label, "", number, true, false, 0, Expiry.NEVER)));
    }

    void route(int rgb, double... xyz) {
        List<Route.Point> points = new ArrayList<>();
        for (int i = 0; i < xyz.length; i += 3) points.add(new Route.Point(xyz[i], xyz[i + 1], xyz[i + 2], ""));
        workspace.apply(Edit.create("test", new Route(UUID.randomUUID(), profile.id(), null, dimension, "Test route", points,
                0xFF000000 | rgb, 2, RouteStyle.CHEVRONS, false, true, false, true, false, 0)));
    }

    @Override
    public void prepare(String dimension, double x, double y, double z, double dx, double dy, double dz, double halfAngle, Scene.Uploader uploader) {
        long now = System.nanoTime();
        if (times != null && last != 0 && timed < times.length) times[timed++] = now - last;
        last = now;
        long before = System.nanoTime();
        scene.update(workspace, dimension, OPTIONS, m -> MarkerMesher.Emphasis.NONE, x, y, z, dx, dy, dz, halfAngle, uploader);
        prepared += System.nanoTime() - before;
    }

    /** Time spent preparing geometry on the CPU since last reset. */
    long prepared;

    @Override
    public Scene scene() {
        return scene;
    }
}
