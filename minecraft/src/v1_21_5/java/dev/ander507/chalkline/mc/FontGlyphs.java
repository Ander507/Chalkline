package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Takes text apart into the font's own quads, so that it can be drawn together with everything else. The font only draws
 * into a buffer here, so its vertices are written down and played back.
 */
final class FontGlyphs {
    private static final int LIGHT = 0x00F000F0;
    private static final Matrix4f HERE = new Matrix4f();

    /** @param page the font texture, as {@link Gpu} wants it */
    record Glyph(Object page, Recorder quads, Matrix4f at) {
        void render(VertexConsumer out) {
            quads.play(out, at);
        }
    }

    private FontGlyphs() { }

    static void collect(Font font, String s, float x, float y, int color, boolean shadow, Matrix4f at, List<Glyph> out) {
        Map<RenderType, Recorder> pages = new IdentityHashMap<>(2);
        // Literal characters only, nothing typed by the player is interpreted
        font.drawInBatch(FormattedCharSequence.forward(s, Style.EMPTY), x, y, color, shadow, HERE,
                type -> pages.computeIfAbsent(type, t -> new Recorder()), Font.DisplayMode.NORMAL, 0, LIGHT);
        pages.forEach((type, quads) -> {
            // The type knows its texture but only tells it by binding it
            type.setupRenderState();
            Object page = RenderSystem.getShaderTexture(0);
            type.clearRenderState();
            out.add(new Glyph(page, quads, at));
        });
    }

    /** Position, colour and texture of each vertex. */
    static final class Recorder implements VertexConsumer {
        private float[] places = new float[5 * 64];
        private int[] colors = new int[64];
        private int count;

        void play(VertexConsumer out, Matrix4f at) {
            Vector3f p = new Vector3f();
            for (int i = 0; i < count; i++) {
                int k = i * 5;
                at.transformPosition(places[k], places[k + 1], places[k + 2], p);
                out.addVertex(p.x, p.y, p.z).setColor(colors[i]).setUv(places[k + 3], places[k + 4]).setUv2(LIGHT & 0xFFFF, LIGHT >>> 16);
            }
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count == colors.length) {
                places = Arrays.copyOf(places, places.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }
            places[count * 5] = x;
            places[count * 5 + 1] = y;
            places[count * 5 + 2] = z;
            count++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            colors[count - 1] = a << 24 | r << 16 | g << 8 | b;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            places[count * 5 - 2] = u;
            places[count * 5 - 1] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
