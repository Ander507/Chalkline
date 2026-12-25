package dev.ander507.chalkline.store;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Sequence;
import dev.ander507.chalkline.store.Exchange.Duplicates;
import dev.ander507.chalkline.store.Exchange.ImportOptions;
import dev.ander507.chalkline.store.Exchange.Preview;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExchangeTest {
    private static final Exchange.ExportOptions ABSOLUTE = new Exchange.ExportOptions(false, 0, 0, 0, true, true);

    private static Exchange.Content content(Workspace.Snapshot s) {
        return new Exchange.Content(s.profiles(), s.groups(), s.markers(), s.routes(), s.sequences(), List.of(), List.of(), s.waypoints());
    }

    private static String export(Exchange.Content c, Exchange.ExportOptions o) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Exchange.write(out, c, o);
        return out.toString(StandardCharsets.UTF_8);
    }

    private static Preview read(String json) throws ExchangeException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        return Exchange.read(new ByteArrayInputStream(bytes), bytes.length);
    }

    private static ImportOptions move(int turns, boolean mirrorX, boolean mirrorZ) {
        return new ImportOptions(null, 0, 0, 0, turns, mirrorX, mirrorZ, null, Duplicates.SKIP);
    }

    /** Imports into an empty workspace and reads the result back. */
    private static Preview apply(Preview p, ImportOptions o) throws Exception {
        Workspace w = new Workspace();
        w.apply(Exchange.plan(p, w, o));
        return read(export(content(w.snapshot()), ABSOLUTE));
    }

    /** Everything about a marker's place, ignoring ids. */
    private static String geometry(Preview p) {
        StringBuilder s = new StringBuilder();
        for (Marker m : p.content().markers()) {
            s.append(m.x()).append(',').append(m.y()).append(',').append(m.z()).append(m.face()).append(m.px()).append(',')
                    .append(m.pz()).append(m.box()).append(m.rotation()).append(';');
        }
        for (Route r : p.content().routes()) s.append(r.points());
        return s.toString();
    }

    @Test
    void relativeExportCarriesNoPlaceTimeOrPrivateText() throws Exception {
        Marker far = Fixtures.marker(MarkerType.BLOCK, 7_000_001, 64, -7_000_001, Face.UP)
                .withText("", "careful").withExpiry(new Expiry(Expiry.Kind.TIME, 4_102_444_800_000L));
        Route route = new Route(UUID.randomUUID(), Fixtures.PROFILE.id(), null, "mod:cave", "",
                List.of(new Route.Point(7_000_003.5, 65, -7_000_001, "")), -1, 1, dev.ander507.chalkline.model.RouteStyle.LINE, false, false, false, true, false, 1_700_000_000_000L);
        String json = export(new Exchange.Content(List.of(Fixtures.PROFILE), List.of(Fixtures.GROUP), List.of(far), List.of(route),
                List.of(), List.of(), List.of(), List.of()), new Exchange.ExportOptions(true, 7_000_001, 64, -7_000_001, false, false));
        for (String secret : new String[]{"700000", "4102444800000", "1700000000000", "careful"}) assertFalse(json.contains(secret), secret);
        Preview p = read(json);
        assertTrue(p.relative());
        assertEquals(0, p.skipped());
        assertEquals(java.util.Set.of("minecraft:overworld", "mod:cave"), p.dimensions());
        assertArrayEquals(new int[]{2, 1, 0}, p.max());
        Marker m = p.content().markers().get(0);
        assertEquals(0, m.x());
        assertEquals(0, m.created());
        assertFalse(m.expiry().temporary());
    }

    @Test
    void importGetsFreshIdsAndKeepsReferences() throws Exception {
        Preview p = read(export(content(Fixtures.rich()), ABSOLUTE));
        assertArrayEquals(new int[]{-29_999_999, -64, -100}, p.min());
        Workspace w = new Workspace();
        w.apply(Exchange.plan(p, w, move(0, false, false)));
        Workspace.Snapshot s = w.snapshot();
        assertEquals(2, s.markers().size());
        assertEquals(1, s.routes().size());
        Sequence seq = s.sequences().get(0);
        assertEquals(s.markers().get(1).id(), seq.steps().get(0).markerId());
        assertFalse(s.profiles().get(0).id().equals(Fixtures.PROFILE.id()));
        assertEquals(s.profiles().get(0).id(), s.groups().get(0).profileId());
        w.undo();
        assertEquals(Workspace.Snapshot.EMPTY.markers(), w.snapshot().markers());
        assertEquals(0, w.profiles().size());
    }

    @Test
    void fourTurnsAndTwoMirrorsAreIdentity() throws Exception {
        Preview original = read(export(content(Fixtures.rich()), ABSOLUTE));
        Preview p = original;
        for (int i = 0; i < 4; i++) p = apply(p, move(1, false, false));
        assertEquals(geometry(original), geometry(p));
        p = apply(apply(original, move(0, true, false)), move(0, true, false));
        assertEquals(geometry(original), geometry(p));
        p = apply(apply(original, move(0, false, true)), move(0, false, true));
        assertEquals(geometry(original), geometry(p));
    }

    @Test
    void pointMarkerAndRouteTurnTogether() throws Exception {
        Marker m = Fixtures.marker(MarkerType.POINT, 5, 64, -2, Face.EAST);
        Route route = new Route(UUID.randomUUID(), Fixtures.PROFILE.id(), null, Fixtures.OVERWORLD, "",
                List.of(new Route.Point(m.x() + m.px(), m.y() + m.py(), m.z() + m.pz(), "")), -1, 1, dev.ander507.chalkline.model.RouteStyle.LINE, false, false, false, true, false, 0);
        Preview p = read(export(new Exchange.Content(List.of(Fixtures.PROFILE), List.of(Fixtures.GROUP), List.of(m), List.of(route),
                List.of(), List.of(), List.of(), List.of()), ABSOLUTE));
        Preview turned = apply(p, move(1, false, false));
        Marker t = turned.content().markers().get(0);
        Route.Point point = turned.content().routes().get(0).points().get(0);
        // Block (5,-2) turns to (2,5); the world point (5.25,-1.25) turns to (2.25,5.25)
        assertEquals(2, t.x());
        assertEquals(5, t.z());
        assertEquals(Face.SOUTH, t.face());
        assertEquals(2.25, t.x() + t.px(), 1e-6);
        assertEquals(5.25, t.z() + t.pz(), 1e-6);
        assertEquals(t.x() + t.px(), point.x(), 1e-6);
        assertEquals(t.z() + t.pz(), point.z(), 1e-6);
        assertEquals(t.x(), (int) Math.floor(point.x()));
    }

    @Test
    void duplicatesAreSkippedReplacedOrKept() throws Exception {
        Workspace.Snapshot one = new Workspace.Snapshot(null, null, List.of(Fixtures.PROFILE), List.of(Fixtures.GROUP),
                List.of(Fixtures.marker(MarkerType.BLOCK, 1, 2, 3, Face.UP)), List.of(), List.of(), List.of(), List.of(), List.of());
        Preview p = read(export(content(one), ABSOLUTE));
        for (Duplicates d : Duplicates.values()) {
            Workspace w = new Workspace(one);
            UUID old = one.markers().get(0).id();
            w.apply(Exchange.plan(p, w, new ImportOptions(Fixtures.PROFILE.id(), 0, 0, 0, 0, false, false, null, d)));
            assertEquals(d == Duplicates.KEEP_BOTH ? 2 : 1, w.markers().size(), d.name());
            assertEquals(d != Duplicates.REPLACE, w.marker(old) != null, d.name());
        }
    }

    @Test
    void outOfRangeResultsAreLeftOut() throws Exception {
        Preview p = read(export(content(Fixtures.rich()), ABSOLUTE));
        Workspace w = new Workspace();
        w.apply(Exchange.plan(p, w, new ImportOptions(null, 100, 0, 0, 0, false, false, "minecraft:the_nether", Duplicates.SKIP)));
        assertEquals(2, w.markers().size());
        w = new Workspace();
        w.apply(Exchange.plan(p, w, new ImportOptions(null, -100, 0, 0, 0, false, false, null, Duplicates.SKIP)));
        assertEquals(1, w.markers().size(), "the marker at the western edge cannot move further west");
    }

    @Test
    void hostileFilesFailWithAKeyOrSkipEntries() throws Exception {
        String head = "{\"format\":\"chalkline\",\"version\":1,";
        assertKey("too_deep", head + "\"x\":" + "[".repeat(100_000));
        assertKey("malformed", head + "/*\"*/\"x\":" + "[".repeat(100_000));
        assertKey("malformed", head + "\"markers\":{}}");
        assertKey("malformed", "[1,2]");
        assertKey("malformed", head);
        assertKey("not_chalkline", "{\"format\":\"other\"}");
        assertKey("version", "{\"format\":\"chalkline\",\"version\":2}");
        assertKey("too_many", head + "\"profiles\":[" + "1,".repeat(200) + "1]}");
        assertKey("too_many", head + "\"routes\":[{\"pts\":[" + "0,".repeat(2000) + "0]}]}");
        ExchangeException big = assertThrows(ExchangeException.class,
                () -> Exchange.read(new ByteArrayInputStream(new byte[1]), Exchange.MAX_BYTES + 1));
        assertEquals("chalkline.import.error.too_large", big.key());
        assertThrows(ExchangeException.class, () -> Exchange.read(new ByteArrayInputStream(new byte[(int) Exchange.MAX_BYTES + 1]), 0));

        String marker = "{\"id\":\"" + UUID.randomUUID() + "\",\"pr\":\"" + Fixtures.PROFILE.id() + "\",\"ty\":\"BLOCK\",\"d\":\"a:b\",\"at\":[%s]}";
        Preview p = read(head + "\"profiles\":[{\"id\":\"" + Fixtures.PROFILE.id() + "\",\"n\":\"a\\u00a7cb\\nc\"}],\"markers\":["
                + marker.formatted("1e400,0,0") + "," + marker.formatted("NaN,0,0") + "," + marker.formatted("{},0,0") + ","
                + marker.formatted("9999999999999999999999,0,0") + "," + marker.formatted("0,5000,0") + ",null]}");
        assertEquals(6, p.skipped());
        assertEquals("acbc", p.content().profiles().get(0).name());
    }

    private static void assertKey(String key, String json) {
        ExchangeException e = assertThrows(ExchangeException.class, () -> read(json));
        assertEquals("chalkline.import.error." + key, e.key());
    }

    @Test
    void fileNamesCannotEscapeOrHitReservedNames() {
        assertEquals("_.._etc_passwd", Exchange.safeFileName("/../etc/passwd"));
        assertEquals("_CON", Exchange.safeFileName("CON"));
        assertEquals("_nul.txt", Exchange.safeFileName("nul.txt"));
        assertEquals("_com1", Exchange.safeFileName("com1"));
        assertEquals("chalkline", Exchange.safeFileName(" .. "));
        assertEquals("Ünïted run", Exchange.safeFileName("Ünïted run. "));
        assertEquals(64, Exchange.safeFileName("a".repeat(500)).length());
    }
}
