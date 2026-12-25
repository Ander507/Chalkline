package dev.ander507.chalkline.geom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ander507.chalkline.edit.Edit;
import dev.ander507.chalkline.edit.Workspace;
import dev.ander507.chalkline.model.Box;
import dev.ander507.chalkline.model.Expiry;
import dev.ander507.chalkline.model.Face;
import dev.ander507.chalkline.model.Marker;
import dev.ander507.chalkline.model.MarkerType;
import dev.ander507.chalkline.model.Outline;
import dev.ander507.chalkline.model.PointShape;
import dev.ander507.chalkline.model.Profile;
import dev.ander507.chalkline.model.Route;
import dev.ander507.chalkline.model.Style;
import dev.ander507.chalkline.model.Symbol;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GeomTest {
    private final Profile profile = Profile.create("p", -1, 0, 0);

    private Marker marker(MarkerType type, int x, int y, int z, Face face, Box box, Outline outline, Expiry expiry) {
        return new Marker(UUID.randomUUID(), profile.id(), null, type, "a:b", x, y, z, face, 0.9f, 0.9f, 0.1f, box, 1,
                Style.of(outline, Symbol.WARNING, 0xEF4444).withPoint(PointShape.RING), "", "", 42, true, false, 0, expiry);
    }

    @Test
    void cellKeysSurviveNegativeCoordinates() {
        for (int c : new int[]{-1_000_000, -64, -1, 0, 1, 937_500}) {
            long key = Cells.key(c, -c / 1000, -c);
            assertEquals(c, Cells.x(key));
            assertEquals(-c / 1000, Cells.y(key));
            assertEquals(-c, Cells.z(key));
        }
        assertEquals(-1, Cells.coord(-0.001));
    }

    @Test
    void segmentsVisitEachCellOnceInOrder() {
        List<Long> seen = new ArrayList<>();
        Cells.along(new Route.Point(-40, 1, 1, ""), new Route.Point(40, 1, 1, ""), seen::add);
        assertEquals(List.of(Cells.key(-2, 0, 0), Cells.key(-1, 0, 0), Cells.key(0, 0, 0), Cells.key(1, 0, 0)), seen);
        seen.clear();
        Cells.along(new Route.Point(10, 0, 10, ""), new Route.Point(-70, 50, -5, ""), seen::add);
        assertEquals(seen.size(), seen.stream().distinct().count());
        assertEquals(Cells.key(-3, 1, -1), seen.get(seen.size() - 1));
    }

    @Test
    void everySymbolPointShapeAndNumberHasArt() {
        for (Symbol symbol : Symbol.values()) {
            if (symbol != Symbol.NONE) assertTrue(!Glyphs.get(symbol.name()).fill().isEmpty() && Glyphs.cell(symbol.name()) >= 0, symbol.name());
        }
        for (int n = 0; n < 10; n++) assertTrue(!Glyphs.get("DIGIT_" + n).fill().isEmpty() && Glyphs.cell("DIGIT_" + n) >= 0);
    }

    /** The generated texture has to show what glyphs.txt says, or symbols in the world and in the menus would differ. */
    @Test
    void atlasMatchesTheGlyphs() throws Exception {
        java.awt.image.BufferedImage atlas = javax.imageio.ImageIO.read(new java.io.File("../minecraft/src/main/resources/assets/chalkline/textures/mark/atlas.png"));
        for (Symbol symbol : Symbol.values()) {
            if (symbol == Symbol.NONE) continue;
            int cell = Glyphs.cell(symbol.name()), solid = 0, expected = 0;
            for (Glyphs.Rect r : Glyphs.get(symbol.name()).fill()) {
                expected += (r.x1() - r.x0()) * (r.y1() - r.y0());
                for (int x = r.x0(); x < r.x1(); x++) for (int y = r.y0(); y < r.y1(); y++) {
                    assertEquals(255, atlas.getRGB(cell % 16 * 16 + 2 + x, cell / 16 * 16 + 2 + y) >>> 24, symbol + " " + x + "," + y);
                }
            }
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) if (atlas.getRGB(cell % 16 * 16 + x, cell / 16 * 16 + y) >>> 24 != 0) solid++;
            assertEquals(expected, solid, symbol.name());
        }
    }

    @Test
    void marksStayWithinTheirBlock() {
        Mesh.Builder builder = new Mesh.Builder();
        MarkerMesher mesher = new MarkerMesher(builder);
        mesher.configure(true, true, 2, 0.42f);
        Box slab = Box.of(0, 0, 0, 1, 0.5, 1);
        for (MarkerType type : MarkerType.values()) for (Outline outline : Outline.values()) for (Face face : Face.ALL) {
            mesher.begin(0, 0, 0);
            mesher.add(marker(type, 0, 0, 0, face, slab, outline, face == Face.UP ? Expiry.DISCONNECT : Expiry.NEVER), MarkerMesher.Emphasis.NONE);
            mesher.finish(null);
            Mesh mesh = builder.build();
            assertNotNull(mesh, type + " " + outline);
            // A point sits on the hit point, which here is outside the slab, and may overhang; the art of a digit has an empty margin
            double pad = type == MarkerType.POINT ? 0.5 : type == MarkerType.NUMBER ? 0.05 : 1e-5, top = type == MarkerType.POINT ? 1 : 0.5;
            for (int v = 0; v < mesh.quads() * 4; v++) {
                float x = mesh.data().getFloat(v * 28), y = mesh.data().getFloat(v * 28 + 4), z = mesh.data().getFloat(v * 28 + 8);
                assertTrue(x >= -pad && x <= 1 + pad && z >= -pad && z <= 1 + pad && y >= -pad && y <= top + pad, type + " " + outline + " " + face + " " + x + " " + y + " " + z);
            }
        }
    }

    // ---- Joined shapes, compared with an answer worked out block by block ----

    private record P(int x, int y, int z) { }

    /** Every unit edge and unit face drawn, with how often. Coordinates are doubled, so that middles are whole numbers. */
    private static final class Drawn implements Scene.Uploader {
        final Map<P, Integer> edges = new HashMap<>(), faces = new HashMap<>();
        private final List<Mesh> meshes = new ArrayList<>();
        private final List<GpuMesh> handles = new ArrayList<>();
        int quads;

        @Override
        public GpuMesh upload(Mesh mesh) {
            GpuMesh handle = new GpuMesh() {
                @Override
                public void close() { }
            };
            meshes.add(mesh);
            handles.add(handle);
            return handle;
        }

        void read(Scene scene) {
            for (Scene.Draw d : scene.draws()) {
                Mesh mesh = meshes.get(handles.indexOf(d.mesh()));
                quads += mesh.quads();
                for (int q = 0; q < mesh.quads(); q++) {
                    int kind = mesh.data().getShort(q * 112 + 26) & 7;
                    if (kind > 1) continue;
                    int[] lo = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, hi = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
                    for (int v = 0; v < 4; v++) for (int a = 0; a < 3; a++) {
                        int at = (int) Math.round(mesh.data().getFloat(q * 112 + v * 28 + a * 4) + (a == 0 ? d.x() : a == 1 ? d.y() : d.z()));
                        lo[a] = Math.min(lo[a], at);
                        hi[a] = Math.max(hi[a], at);
                    }
                    for (int x = lo[0]; x < Math.max(hi[0], lo[0] + 1); x++) for (int y = lo[1]; y < Math.max(hi[1], lo[1] + 1); y++) for (int z = lo[2]; z < Math.max(hi[2], lo[2] + 1); z++) {
                        P middle = new P(2 * x + (hi[0] > lo[0] ? 1 : 0), 2 * y + (hi[1] > lo[1] ? 1 : 0), 2 * z + (hi[2] > lo[2] ? 1 : 0));
                        (kind == 0 ? faces : edges).merge(middle, 1, Integer::sum);
                    }
                }
            }
        }
    }

    private static final Scene.Options JOINED = new Scene.Options(true, false, 1, 0.42f, true, 200, 0.75, 1, true, 1, false, 32, 1, false, false);

    private Marker plain(P p, Outline outline, int rgb) {
        return new Marker(UUID.randomUUID(), profile.id(), null, MarkerType.BLOCK, "a:b", p.x, p.y, p.z, Face.UP, 0.5f, 1, 0.5f, Box.FULL, 0,
                Style.of(outline, Symbol.NONE, rgb), "", "", 0, true, false, 0, Expiry.NEVER);
    }

    private Drawn draw(Workspace ws, Scene scene) {
        Drawn drawn = new Drawn();
        do scene.update(ws, "a:b", JOINED, m -> MarkerMesher.Emphasis.NONE, 32, 2, -140, 0, 0, 1, 1.2, drawn);
        while (scene.rebuiltLastFrame() > 0);
        drawn.read(scene);
        return drawn;
    }

    private Drawn draw(Set<P> shape) {
        Workspace ws = new Workspace();
        ws.apply(Edit.create("p", profile));
        for (P p : shape) ws.apply(Edit.create("m", plain(p, Outline.SURFACE, 0x42D68A)));
        return draw(ws, new Scene());
    }

    private static void same(Map<P, Integer> expected, Map<P, Integer> actual, Set<P> shape) {
        Set<Map.Entry<P, Integer>> missing = new HashSet<>(expected.entrySet()), extra = new HashSet<>(actual.entrySet());
        missing.removeAll(actual.entrySet());
        extra.removeAll(expected.entrySet());
        assertTrue(missing.isEmpty() && extra.isEmpty(), () -> "missing " + missing + ", extra " + extra + ", blocks " + shape.size());
    }

    private static void check(Set<P> shape, Drawn drawn) {
        Map<P, Integer> faces = new HashMap<>(), edges = new HashMap<>();
        for (P p : shape) {
            for (Face f : Face.ALL) {
                if (!shape.contains(new P(p.x + f.dx, p.y + f.dy, p.z + f.dz))) faces.merge(new P(2 * p.x + 1 + f.dx, 2 * p.y + 1 + f.dy, 2 * p.z + 1 + f.dz), 1, Integer::sum);
            }
            for (int axis = 0; axis < 3; axis++) for (int corner = 0; corner < 4; corner++) {
                int[] mid = {2 * p.x + 1, 2 * p.y + 1, 2 * p.z + 1};
                int a = axis == 0 ? 1 : 0, b = axis == 2 ? 1 : 2;
                mid[a] += (corner & 1) * 2 - 1;
                mid[b] += (corner & 2) - 1;
                boolean[] in = new boolean[4];
                int count = 0;
                for (int i = 0; i < 4; i++) {
                    int[] c = mid.clone();
                    c[a] += (i & 1) * 2 - 1;
                    c[b] += (i & 2) - 1;
                    in[i] = shape.contains(new P(Math.floorDiv(c[0], 2), Math.floorDiv(c[1], 2), Math.floorDiv(c[2], 2)));
                    if (in[i]) count++;
                }
                // One block or three around an edge: a fold. Two side by side: flat, nothing to draw. Two that only touch: a fold each
                boolean touching = count == 2 && in[0] == in[3];
                if (count == 1 || count == 3 || touching) edges.put(new P(mid[0], mid[1], mid[2]), touching ? 4 : 2);
            }
        }
        same(faces, drawn.faces, shape);
        same(edges, drawn.edges, shape);
    }

    @Test
    void shapesAreDrawnAsOne() {
        // Rectangle, L, ring with a hole, stairs, wall on a floor, separate pieces; all across the cell border at 32
        Set<P> rectangle = new HashSet<>(), l = new HashSet<>(), ring = new HashSet<>(), stairs = new HashSet<>(), wall = new HashSet<>(), apart = new HashSet<>();
        for (int x = 29; x < 36; x++) for (int z = -3; z < 4; z++) {
            rectangle.add(new P(x, 5, z));
            if (x < 31 || z > 1) l.add(new P(x, 5, z));
            if (x < 31 || x > 33 || z < -1 || z > 1) ring.add(new P(x, 5, z));
            for (int y = 29; y <= x; y++) stairs.add(new P(x, y, z));
            wall.add(new P(x, 31, z));
            if (z == 0) for (int y = 32; y < 35; y++) wall.add(new P(x, y, z));
            if (x % 3 == 0 || z == -3) apart.add(new P(x, 5, z));
        }
        for (Set<P> shape : List.of(rectangle, l, ring, stairs, wall, apart)) check(shape, draw(shape));
        assertTrue(draw(rectangle).quads <= 60, "a joined area costs a handful of quads, not one per block");
    }

    @Test
    void randomShapesMatchTheBlockByBlockAnswer() {
        Random random = new Random(5);
        for (int round = 0; round < 60; round++) {
            Set<P> shape = new HashSet<>();
            int blocks = 1 + random.nextInt(90);
            for (int i = 0; i < blocks; i++) shape.add(new P(29 + random.nextInt(6), -3 + random.nextInt(6), -35 + random.nextInt(6)));
            check(shape, draw(shape));
        }
    }

    @Test
    void changingOneBlockUpdatesTheShapeAcrossACellBorder() {
        Workspace ws = new Workspace();
        ws.apply(Edit.create("p", profile));
        Set<P> shape = new HashSet<>();
        Marker edge = null;
        for (int x = 28; x < 36; x++) for (int z = 0; z < 3; z++) {
            P p = new P(x, 0, z);
            Marker m = plain(p, Outline.SURFACE, 0x42D68A);
            ws.apply(Edit.create("m", m));
            shape.add(p);
            if (x == 32 && z == 1) edge = m;
        }
        Scene scene = new Scene();
        Drawn drawn = draw(ws, scene);
        check(shape, drawn);
        ws.apply(new Edit("m", List.of(new dev.ander507.chalkline.edit.Change(edge, null))));
        shape.remove(new P(32, 0, 1));
        drawn.edges.clear();
        drawn.faces.clear();
        do scene.update(ws, "a:b", JOINED, m -> MarkerMesher.Emphasis.NONE, 32, 2, -140, 0, 0, 1, 1.2, drawn);
        while (scene.rebuiltLastFrame() > 0);
        drawn.read(scene);
        check(shape, drawn);
    }

    @Test
    void coloursStayApartWithoutHiddenSurfaces() {
        Workspace ws = new Workspace();
        ws.apply(Edit.create("p", profile));
        for (int x = 0; x < 4; x++) ws.apply(Edit.create("m", plain(new P(x, 0, 0), Outline.SURFACE, x < 2 ? 0x42D68A : 0xFF5C64)));
        Drawn drawn = draw(ws, new Scene());
        assertTrue(drawn.edges.containsKey(new P(4, 2, 1)), "the boundary between two colours is drawn");
        assertTrue(!drawn.faces.containsKey(new P(4, 1, 1)), "nothing is drawn where two marked blocks touch");
        for (int n : drawn.faces.values()) assertEquals(1, n);
    }

    private static final class FakeGpu implements Scene.Uploader {
        int uploaded;
        int closed;

        @Override
        public GpuMesh upload(Mesh mesh) {
            uploaded++;
            return () -> closed++;
        }
    }

    @Test
    void sceneRebuildsOnlyWhenDirtyCullsAndClosesMeshes() {
        Workspace ws = new Workspace();
        ws.apply(Edit.create("p", profile));
        Marker ahead = marker(MarkerType.BLOCK, 0, 0, 10, Face.UP, Box.FULL, Outline.CONTOUR, Expiry.NEVER);
        ws.apply(Edit.create("m", ahead));
        ws.apply(Edit.create("m", marker(MarkerType.BLOCK, 0, 0, -80, Face.UP, Box.FULL, Outline.CONTOUR, Expiry.NEVER)));
        ws.apply(Edit.create("m", marker(MarkerType.BLOCK, 0, 0, 4000, Face.UP, Box.FULL, Outline.CONTOUR, Expiry.NEVER)));
        Scene scene = new Scene();
        FakeGpu gpu = new FakeGpu();
        Scene.Options options = new Scene.Options(true, false, 1, 0.36f, true, 96, 0.75, 1, true, 1, true, 32, 1, false, false);
        Runnable frame = () -> scene.update(ws, "a:b", options, m -> MarkerMesher.Emphasis.NONE, 0.5, 2, 0.5, 0, 0, 1, 0.7, gpu);

        frame.run();
        assertEquals(1, scene.draws().size(), "behind and far away are culled");
        assertEquals(1, gpu.uploaded);
        frame.run();
        assertEquals(0, scene.rebuiltLastFrame());
        assertEquals(1, gpu.uploaded);

        ws.apply(Edit.update("m", ahead, ahead.withNumber(3)));
        frame.run();
        assertEquals(1, scene.rebuiltLastFrame());
        assertEquals(2, gpu.uploaded);
        assertEquals(1, gpu.closed);

        scene.close();
        assertEquals(gpu.uploaded, gpu.closed);
        assertTrue(scene.draws().isEmpty());
    }
}
