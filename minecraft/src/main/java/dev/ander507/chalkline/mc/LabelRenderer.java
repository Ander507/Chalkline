package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.ander507.chalkline.geom.Glyphs;
import dev.ander507.chalkline.geom.GpuMesh;
import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.geom.WaypointLayer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Turns waypoint labels and the texts of marks into one small mesh per frame: all panels and icons from Chalkline's atlas, then the
 * text per font texture. Depth tested like everything else, and it writes depth so that water behind a label stays behind.
 */
final class LabelRenderer {
    /** Blocks per font pixel of a mark's own text at scale 1. */
    private static final float NOTE_UNIT = 0.025f;
    private static final int LIGHT = 0x00F000F0, NAME = 0xFFF8FAFC, DETAIL = 0xFFC4C4CC, COORDINATES = 0xFFA1A1AA;

    /** @param page null for the atlas */
    record Batch(Object page, int firstQuad, int quads) { }

    /**
     * Passes vertices on and counts them: how many quads a glyph takes depends on its shadow. The last two methods do
     * not exist in every Minecraft version, and text never uses them.
     */
    private static final class Counter implements VertexConsumer {
        private VertexConsumer out;
        private int vertices;

        Counter of(VertexConsumer target) {
            out = target;
            vertices = 0;
            return this;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            vertices++;
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            out.setColor(r, g, b, a);
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            out.setColor(argb);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }

        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        public VertexConsumer setLineWidth(float w) {
            return this;
        }
    }

    private final Counter counter = new Counter();
    private final ByteBufferBuilder memory = new ByteBufferBuilder(16384);
    private final List<Batch> batches = new ArrayList<>();
    private final List<FontGlyphs.Glyph> glyphs = new ArrayList<>();
    private GpuMesh mesh;
    private int quads;

    List<Batch> batches() {
        return batches;
    }

    GpuMesh mesh() {
        return mesh;
    }

    /**
     * Outside any render pass. Returns the largest number of quads drawn at once.
     *
     * @param notes the texts and numbers that belong to marks
     */
    int build(WaypointLayer layer, List<Scene.Label> notes, Vec3 camera, Font font, Quaternionf orientation) {
        batches.clear();
        if (mesh != null) mesh.close();
        mesh = null;
        List<WaypointLayer.Label> labels = layer == null ? List.of() : layer.labels();
        if (labels.isEmpty() && notes.isEmpty()) return 0;
        BufferBuilder out = new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP);
        quads = 0;
        glyphs.clear();
        for (int i = 0; i < notes.size(); i++) note(out, notes.get(i), camera, font, orientation);
        for (int i = 0; i < labels.size(); i++) waypoint(out, labels.get(i), layer.options(), font, orientation);
        if (quads > 0) batches.add(new Batch(null, 0, quads));
        // Few font pages are in play, so a pass over the glyphs per page is cheap
        for (int i = 0; i < glyphs.size(); i++) {
            if (glyphs.get(i) == null) continue;
            Object page = glyphs.get(i).page();
            int first = quads;
            for (int j = i; j < glyphs.size(); j++) {
                FontGlyphs.Glyph g = glyphs.get(j);
                if (g == null || !g.page().equals(page)) continue;
                g.render(counter.of(out));
                quads += counter.vertices / 4;
                glyphs.set(j, null);
            }
            batches.add(new Batch(page, first, quads - first));
        }
        MeshData built = out.build();
        if (built == null) {
            batches.clear();
            return 0;
        }
        try (built) {
            mesh = Gpu.upload("Chalkline labels", built.vertexBuffer());
        }
        int most = 0;
        for (Batch b : batches) most = Math.max(most, b.quads);
        return most;
    }

    private void note(BufferBuilder out, Scene.Label l, Vec3 camera, Font font, Quaternionf orientation) {
        int color = faded(l.color(), l.alpha()), back = faded(l.background(), l.alpha());
        float unit = NOTE_UNIT * l.scale(), width = font.width(l.text());
        Matrix4f at = new Matrix4f().translation((float) (l.x() - camera.x), (float) (l.y() - camera.y), (float) (l.z() - camera.z))
                .rotate(orientation).scale(unit, -unit, unit);
        float x = -width / 2f, y = -font.lineHeight / 2f;
        if ((back >>> 24) >= 8) quad(out, at, x - 1, y - 1, x + width, y + font.lineHeight, solid(), back);
        text(font, l.text(), x, y, color, l.shadow(), new Matrix4f(at).translate(0, 0, 0.06f));
    }

    private void waypoint(BufferBuilder out, WaypointLayer.Label l, WaypointLayer.Options o, Font font, Quaternionf orientation) {
        if (l.alpha < 0.03f) return;
        float unit = (float) l.unit;
        Matrix4f at = new Matrix4f().translation((float) l.x, (float) l.y, (float) l.z).rotate(orientation).scale(unit, -unit, unit);
        panel(out, at, l, o);
        // A hair in front of the panel
        Matrix4f front = new Matrix4f(at).translate(0, 0, 0.06f);
        if (l.icon) {
            float[] uv = Glyphs.atlas(l.waypoint.icon() == dev.ander507.chalkline.model.Symbol.NONE ? "PIN" : l.waypoint.icon().name());
            quad(out, front, l.iconX(), l.iconY(), l.iconX() + Glyphs.SIZE, l.iconY() + Glyphs.SIZE, uv, faded(l.waypoint.color(), l.alpha));
        }
        int x = l.textX(), y = l.textY();
        text(font, l.name, x, y, faded(NAME, l.alpha), o.shadow(), front);
        text(font, l.detail, x + l.nameWidth, y, faded(DETAIL, l.alpha), o.shadow(), front);
        text(font, l.coordinates, x, l.twoLines() ? y + 10 : y, faded(COORDINATES, l.alpha), o.shadow(), front);
    }

    /** A spot in the atlas that is wholly filled. */
    private static float[] solid() {
        float[] uv = Glyphs.atlas("PANEL");
        float u = (uv[0] + uv[2]) / 2, v = (uv[1] + uv[3]) / 2;
        return new float[] {u, v, u, v};
    }

    /** Charcoal with the corner pixels left out, and a caret in the waypoint's colour that points at its place. */
    private void panel(BufferBuilder out, Matrix4f at, WaypointLayer.Label l, WaypointLayer.Options o) {
        float[] solid = solid();
        float alpha = (float) Math.min(1, o.background() + (l.selected ? 0.15 : 0)) * l.alpha;
        if (o.background() > 0.02) {
            int c = faded(0xFF101113, alpha);
            quad(out, at, l.left + 1, l.top, l.right - 1, l.top + 1, solid, c);
            quad(out, at, l.left, l.top + 1, l.right, l.bottom - 1, solid, c);
            quad(out, at, l.left + 1, l.bottom - 1, l.right - 1, l.bottom, solid, c);
        }
        int c = faded(l.waypoint.color(), l.alpha);
        quad(out, at, -2, l.bottom, 3, l.bottom + 1, solid, c);
        quad(out, at, -1, l.bottom + 1, 2, l.bottom + 2, solid, c);
        quad(out, at, 0, l.bottom + 2, 1, l.bottom + 3, solid, c);
    }

    private void text(Font font, String s, float x, float y, int color, boolean shadow, Matrix4f at) {
        if (s.isEmpty() || (color >>> 24) < 8) return; // The font treats almost invisible colours as opaque
        FontGlyphs.collect(font, s, x, y, color, shadow, at, glyphs);
    }

    private void quad(BufferBuilder out, Matrix4f at, float x0, float y0, float x1, float y1, float[] uv, int color) {
        out.addVertex(at, x0, y0, 0).setColor(color).setUv(uv[0], uv[1]).setLight(LIGHT);
        out.addVertex(at, x0, y1, 0).setColor(color).setUv(uv[0], uv[3]).setLight(LIGHT);
        out.addVertex(at, x1, y1, 0).setColor(color).setUv(uv[2], uv[3]).setLight(LIGHT);
        out.addVertex(at, x1, y0, 0).setColor(color).setUv(uv[2], uv[1]).setLight(LIGHT);
        quads++;
    }

    static int faded(int argb, float alpha) {
        return Math.round((argb >>> 24) * Math.max(0, Math.min(1, alpha))) << 24 | argb & 0xFFFFFF;
    }
}
