package dev.ander507.chalkline.geom;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Quads ready for the GPU, 28 bytes per vertex: position (3 floats), colour (RGBA bytes), UV0 (2 floats), UV2 (2 shorts).
 * That is Minecraft's POSITION_COLOR_TEX_LIGHTMAP layout, which every supported version has. The mark shader reads it as
 * follows; {@code mark_vertex.glsl} is the other half of this contract.
 *
 * <pre>
 * UV2.y  bits 0-2  kind: 0 fill, 1 line on a face, 2 symbol, 3 point shape, 4 route strip, 5 line facing the camera
 *        bit  3    lines: outer border of the ribbon (else its centre). Strips: animated
 *        bit  4,5  lines: which way cross(normal, direction) has to go, for the first and the second normal
 *        bits 6-8, 9-11  lines: normal of the face the ribbon lies in, and of the one that takes over when it looks away
 *        bit  12   lines: this is the far end
 *        bit  13   lines: reach around the corner at this end
 *        bit  15   lines: reach around the corner only when the first face looks away
 *        bit  14   lines: the ribbon lies entirely on one side of the edge
 * UV2.x  lines: direction, octahedral. Point shapes: which one. Strips: pattern | length to half width ratio * 256 << 2
 * UV0    lines: distance along in blocks, pattern * 64 + width in pixels. Symbols: atlas texel. Others: local position
 * </pre>
 * Quads are ordered fills, lines, symbols, so that each lies on top of the previous.
 */
public record Mesh(ByteBuffer data, int quads) {
    public static final int VERTEX_BYTES = 28;
    public static final int QUAD_BYTES = VERTEX_BYTES * 4;

    static final int FILL = 0, LINE = 1, SYMBOL = 2, SHAPE = 3, STRIP = 4, FREE_LINE = 5;
    static final int SOLID = 0, DASHED = 1, DOTTED = 2, CHALK = 3, OPEN = 4;
    static final int OUTER = 8, ANIMATED = 8, SIDE_1 = 16, SIDE_2 = 32, FAR_END = 4096, CORNER = 8192, INSET = 16384, AWAY_ONLY = 32768;

    /** Collects quads. Reused between builds to avoid garbage. */
    public static final class Builder {
        private final ByteBuffer[] layers = {allocate(1 << 14), allocate(1 << 16), allocate(1 << 14)};
        private int argb, data;
        private ByteBuffer out;

        private static ByteBuffer allocate(int bytes) {
            return ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
        }

        public void clear() {
            for (ByteBuffer b : layers) b.clear();
        }

        /** Starts a quad; exactly four {@link #vertex} calls must follow. */
        void quad(int kind, int argb) {
            int layer = kind == FILL ? 0 : kind == LINE || kind == FREE_LINE ? 1 : 2;
            if (layers[layer].remaining() < QUAD_BYTES) {
                ByteBuffer full = layers[layer].flip();
                layers[layer] = allocate(full.capacity() * 2).put(full);
            }
            out = layers[layer];
            this.argb = argb;
            data = kind;
        }

        void vertex(double x, double y, double z, float u, float v, int info, int flags) {
            out.putFloat((float) x).putFloat((float) y).putFloat((float) z);
            out.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
            out.putFloat(u).putFloat(v).putShort((short) info).putShort((short) (data | flags));
        }

        public Mesh build() {
            int bytes = 0;
            for (ByteBuffer b : layers) bytes += b.position();
            if (bytes == 0) return null;
            ByteBuffer all = allocate(bytes);
            for (ByteBuffer b : layers) all.put(b.flip());
            clear();
            return new Mesh(all.flip(), bytes / QUAD_BYTES);
        }
    }

    /** Packs a direction into two bytes. Exact along the axes. */
    static int direction(double x, double y, double z) {
        double n = Math.abs(x) + Math.abs(y) + Math.abs(z);
        double u = x / n, v = y / n;
        if (z < 0) {
            double k = (1 - Math.abs(v)) * (u >= 0 ? 1 : -1);
            v = (1 - Math.abs(u)) * (v >= 0 ? 1 : -1);
            u = k;
        }
        return (int) Math.round((u + 1) * 127) | (int) Math.round((v + 1) * 127) << 8;
    }
}
