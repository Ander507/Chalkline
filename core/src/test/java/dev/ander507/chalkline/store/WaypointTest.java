package dev.ander507.chalkline.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ander507.chalkline.app.Marking;
import dev.ander507.chalkline.edit.Change;
import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.geom.WaypointLayer;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Waypoint;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WaypointTest {
    private static final WaypointLayer.Options OPTIONS = new WaypointLayer.Options(true, WaypointLayer.Parts.STANDARD, 512, 0.8, 24, 1, 0.6, false, true);

    private static Workspace with(List<Waypoint> list) {
        Workspace ws = new Workspace();
        ws.apply(new Edit("t", list.stream().map(w -> new Change(null, w)).toList()));
        return ws;
    }

    /** Looking along negative z from the origin, 1920 by 1080. */
    private static WaypointLayer.Camera camera(double x, double y, double z, double far) {
        double tanY = Math.tan(Math.toRadians(35));
        return new WaypointLayer.Camera(x, y, z, 1, 0, 0, 0, 1, 0, 0, 0, -1, tanY * 16 / 9, tanY, 1920, 1080, far);
    }

    private static List<WaypointLayer.Label> labels(Workspace ws, WaypointLayer.Options o, UUID selected, WaypointLayer.Camera c) {
        WaypointLayer layer = new WaypointLayer();
        layer.update(ws, Fixtures.OVERWORLD, o, selected, c, s -> s.length() * 6);
        return layer.labels();
    }

    @Test
    void portalCoordinates() {
        Waypoint w = Fixtures.waypoint("a", -9, 70, 17);
        Waypoint n = w.throughPortal(UUID.randomUUID(), "a", 1);
        assertEquals(List.of(Waypoint.NETHER, -2, 70, 2), List.of(n.dimension(), n.x(), n.y(), n.z())); // Rounded down, like the game
        Waypoint back = n.throughPortal(UUID.randomUUID(), "a", 1);
        assertEquals(List.of(Waypoint.OVERWORLD, -16, 16), List.of(back.dimension(), back.x(), back.z()));
        assertNull(w.withPosition(Waypoint.END, 0, 0, 0).throughPortal(w.id(), "", 0));
        assertNull(w.withPosition(Waypoint.NETHER, 5_000_000, 0, 0).throughPortal(w.id(), "", 0)); // Outside the world
    }

    @Test
    void undoMoveExpireAndDelete() {
        Workspace ws = new Workspace(Fixtures.rich());
        Waypoint w = Fixtures.waypoint("b", 1000, 64, 1000);
        ws.apply(Edit.create("t", w));
        Waypoint moved = w.withPosition(Waypoint.END, 5, 60, 5);
        ws.apply(Edit.update("t", w, moved));
        assertEquals(1, ws.waypointIndex(Waypoint.END).size());
        ws.undo();
        assertEquals(0, ws.waypointIndex(Waypoint.END).size());
        assertEquals(w, ws.waypoint(w.id()));
        ws.undo();
        assertNull(ws.waypoint(w.id()));
        ws.redo();
        ws.apply(Edit.update("t", w, w.withExpiry(Expiry.in(5, 1000))));
        assertEquals(0, ws.expire(5999, false));
        assertEquals(1, ws.expire(6000, false));
        assertNull(ws.waypoint(w.id()));

        // Belongs to the profile, so it goes and comes back with it; the other one does not
        int before = ws.waypoints().size();
        ws.apply(Marking.duplicate(ws, Fixtures.PROFILE, "copy", 1));
        assertEquals(before + 1, ws.waypoints().size());
        ws.undo();
        ws.apply(Marking.delete("t", ws, List.of(Fixtures.PROFILE)));
        assertEquals(before - 1, ws.waypoints().size());
        ws.undo();
        assertEquals(before, ws.waypoints().size());
    }

    @Test
    void hiddenProfilesHideTheirWaypoints() {
        Workspace ws = new Workspace(Fixtures.rich());
        Waypoint pit = ws.waypoints().stream().filter(w -> w.profileId() != null).findFirst().orElseThrow().withVisible(true);
        assertTrue(ws.shown(pit));
        ws.apply(Edit.update("t", Fixtures.PROFILE, Fixtures.PROFILE.withVisible(false)));
        assertFalse(ws.shown(pit));
        assertTrue(ws.shown(pit.withProfile(null)));
    }

    @Test
    void importingTwiceAddsOnce() throws Exception {
        Waypoint w = Fixtures.waypoint("c", 1_234_567, 64, -7);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Exchange.write(out, new Exchange.Content(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(w)),
                new Exchange.ExportOptions(true, w.x(), w.y(), w.z(), true, true));
        assertFalse(out.toString("UTF-8").contains("1234567")); // Relative files do not give the place away
        Exchange.Preview p = Exchange.read(new ByteArrayInputStream(out.toByteArray()), out.size());
        Exchange.ImportOptions o = new Exchange.ImportOptions(null, 10, 60, 10, 0, false, false, null, Exchange.Duplicates.SKIP);
        Workspace ws = new Workspace();
        ws.apply(Exchange.plan(p, ws, o));
        ws.apply(Exchange.plan(p, ws, o));
        assertEquals(1, ws.waypoints().size());
        Waypoint got = ws.waypoints().iterator().next();
        assertEquals(List.of("c", 10, 60, 10), List.of(got.name(), got.x(), got.y(), got.z()));
    }

    @Test
    void labelsNeverOverlapAndSitOnWholePixels() {
        Random r = new Random(5);
        List<Waypoint> list = new ArrayList<>();
        for (int i = 0; i < 400; i++) list.add(Fixtures.waypoint("Place " + i, r.nextInt(600) - 300, r.nextInt(100) - 20, -r.nextInt(500)));
        WaypointLayer.Camera c = camera(0.3, 40.7, 0.1, 288);
        List<WaypointLayer.Label> labels = labels(with(list), OPTIONS, list.get(3).id(), c);
        assertTrue(labels.size() > 8 && labels.size() <= 24, "" + labels.size());
        List<double[]> boxes = new ArrayList<>();
        for (WaypointLayer.Label l : labels) {
            double depth = -l.z, px = l.x / depth / c.tanX() * 960, py = -l.y / depth / c.tanY() * 540, font = l.unit / depth / c.tanY() * 540;
            assertEquals(2, font, 1e-6); // The same size on screen at every distance
            assertEquals(Math.round(px), px, 1e-6);
            assertEquals(Math.round(py), py, 1e-6);
            assertTrue(depth <= 288 + 1e-6);
            double[] b = {px + l.left * font, py + l.top * font, px + l.right * font, py + l.bottom * font};
            for (double[] o : boxes) assertFalse(b[0] < o[2] && b[2] > o[0] && b[1] < o[3] && b[3] > o[1], l.waypoint.name());
            boxes.add(b);
        }
    }

    @Test
    void rangeDetailAndCrowding() {
        Waypoint near = Fixtures.waypoint("Near", 0, 0, -40), behind = Fixtures.waypoint("Behind", 1, 0, -60), far = Fixtures.waypoint("Far", 200, 0, -600);
        Workspace ws = with(List.of(near, behind, far));
        List<WaypointLayer.Label> labels = labels(ws, OPTIONS, null, camera(0, 5, 0, 1000));
        assertEquals("Near", labels.get(0).name);
        assertEquals(" · 40m", labels.get(0).detail);
        assertTrue(labels.stream().noneMatch(l -> l.name.equals("Behind"))); // Only its icon, or nothing
        assertTrue(labels.stream().noneMatch(l -> l.waypoint.equals(far)));
        // The selected one wins the place, and a waypoint can carry its own range and detail
        assertEquals("Behind", labels(ws, OPTIONS, behind.id(), camera(0, 5, 0, 1000)).get(0).name);
        ws.apply(Edit.update("t", far, far.withRange(2000).withDetail(Waypoint.Detail.DETAILED)));
        WaypointLayer.Label l = labels(ws, OPTIONS, far.id(), camera(0, 5, 0, 1000)).get(0);
        assertEquals("200 0 -600", l.coordinates);
        assertEquals("", labels(ws, new WaypointLayer.Options(true, OPTIONS.parts(), 512, 0.8, 24, 1, 0.6, false, false), far.id(), camera(0, 5, 0, 1000)).get(0).coordinates);
        assertTrue(labels(ws, new WaypointLayer.Options(false, OPTIONS.parts(), 512, 0.8, 24, 1, 0.6, false, true), null, camera(0, 5, 0, 1000)).isEmpty());
    }

    @Test
    void distances() {
        assertEquals("0m", WaypointLayer.distance(0.2));
        assertEquals("999m", WaypointLayer.distance(999.4));
        assertEquals("1.2km", WaypointLayer.distance(1234));
        assertEquals("12km", WaypointLayer.distance(12_345));
    }
}
