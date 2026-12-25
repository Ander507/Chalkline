package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.ander507.chalkline.geom.Glyphs;
import dev.ander507.chalkline.geom.WaypointLayer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Turns the laid out waypoint labels into one small mesh per frame: all panels and icons from Chalkline's atlas, then the
 * text per font texture. Depth tested like everything else, and it writes depth so that water behind a label stays behind.
 */
final class LabelRenderer {
    private static final int LIGHT = 0x00F000F0, NAME = 0xFFF8FAFC, DETAIL = 0xFFC4C4CC, COORDINATES = 0xFFA1A1AA;

    /** @param texture null for the atlas */
    record Batch(GpuTextureView texture, int firstQuad, int quads) { }

    /** Passes vertices on and counts them: how many quads a glyph takes depends on its shadow. */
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
        public VertexConsumer setUv3(float u, float v) {
            out.setUv3(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            out.setNormal(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float w) {
            out.setLineWidth(w);
            return this;
        }
    }

    private final Counter counter = new Counter();
    private final ByteBufferBuilder memory = new ByteBufferBuilder(16384);
    private final List<Batch> batches = new ArrayList<>();
    private final List<TextRenderable> glyphs = new ArrayList<>();
    private final List<Matrix4f> places = new ArrayList<>();
    private GpuBuffer buffer;
    private int quads;

    List<Batch> batches() {
        return batches;
    }

    GpuBuffer buffer() {
        return buffer;
    }

    /** Outside any render pass. Returns the largest number of quads drawn at once. */
    int build(WaypointLayer layer, Font font, Quaternionf orientation) {
        batches.clear();
        if (buffer != null) buffer.close();
        buffer = null;
        List<WaypointLayer.Label> labels = layer == null ? List.of() : layer.labels();
        if (labels.isEmpty()) return 0;
        WaypointLayer.Options o = layer.options();
        BufferBuilder out = new BufferBuilder(memory, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP);
        quads = 0;
        glyphs.clear();
        places.clear();
        for (int i = 0; i < labels.size(); i++) {
            WaypointLayer.Label l = labels.get(i);
            if (l.alpha < 0.03f) continue;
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
        if (quads > 0) batches.add(new Batch(null, 0, quads));
        // Few font pages are in play, so a pass over the glyphs per page is cheap
        for (int i = 0; i < glyphs.size(); i++) {
            if (glyphs.get(i) == null) continue;
            GpuTextureView page = glyphs.get(i).textureView();
            int first = quads;
            for (int j = i; j < glyphs.size(); j++) {
                TextRenderable g = glyphs.get(j);
                if (g == null || g.textureView() != page) continue;
                g.render(places.get(j), counter.of(out), LIGHT, true);
                quads += counter.vertices / 4;
                glyphs.set(j, null);
            }
            batches.add(new Batch(page, first, quads - first));
        }
        MeshData mesh = out.build();
        if (mesh == null) {
            batches.clear();
            return 0;
        }
        try (mesh) {
            buffer = RenderSystem.getDevice().createBuffer(() -> "Chalkline labels", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
        }
        int most = 0;
        for (Batch b : batches) most = Math.max(most, b.quads);
        return most;
    }

    /** Charcoal with the corner pixels left out, and a caret in the waypoint's colour that points at its place. */
    private void panel(BufferBuilder out, Matrix4f at, WaypointLayer.Label l, WaypointLayer.Options o) {
        float[] uv = Glyphs.atlas("PANEL");
        float u = (uv[0] + uv[2]) / 2, v = (uv[1] + uv[3]) / 2;
        float[] solid = {u, v, u, v};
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

    private void text(Font font, String s, int x, int y, int color, boolean shadow, Matrix4f at) {
        if (s.isEmpty() || (color >>> 24) < 8) return; // The font treats almost invisible colours as opaque
        // Literal characters only, nothing typed by the player is interpreted
        font.prepareText(FormattedCharSequence.forward(s, Style.EMPTY), x, y, color, shadow, false, 0).visit(new Font.GlyphVisitor() {
            @Override
            public void acceptRenderable(TextRenderable t) {
                glyphs.add(t);
                places.add(at);
            }
        });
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
