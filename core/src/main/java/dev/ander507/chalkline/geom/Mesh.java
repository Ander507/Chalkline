package dev.ander507.chalkline.geom;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Quads ready for the GPU: 16 bytes per vertex, three floats of position followed by RGBA bytes. This is Minecraft's
 * POSITION_COLOR layout on every supported version. Opaque quads come first, blended ones after.
 */
public record Mesh(ByteBuffer data, int opaqueQuads, int blendedQuads) {
    public static final int VERTEX_BYTES = 16;
    public static final int QUAD_BYTES = VERTEX_BYTES * 4;

    public int quads() {
        return opaqueQuads + blendedQuads;
    }

    /** Collects quads. Reused between builds to avoid garbage. */
    public static final class Builder {
        private ByteBuffer opaque = allocate(1 << 16);
        private ByteBuffer blended = allocate(1 << 14);

        private static ByteBuffer allocate(int bytes) {
            return ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
        }

        public void clear() {
            opaque.clear();
            blended.clear();
        }

        /** Four corners in order around the quad. Fully transparent quads are dropped. */
        public void quad(double x0, double y0, double z0, double x1, double y1, double z1,
                         double x2, double y2, double z2, double x3, double y3, double z3, int argb) {
            int a = argb >>> 24;
            if (a == 0) return;
            ByteBuffer b;
            if (a == 255) {
                if (opaque.remaining() < QUAD_BYTES) opaque = grow(opaque);
                b = opaque;
            } else {
                if (blended.remaining() < QUAD_BYTES) blended = grow(blended);
                b = blended;
            }
            vertex(b, x0, y0, z0, argb);
            vertex(b, x1, y1, z1, argb);
            vertex(b, x2, y2, z2, argb);
            vertex(b, x3, y3, z3, argb);
        }

        private static void vertex(ByteBuffer b, double x, double y, double z, int argb) {
            b.putFloat((float) x).putFloat((float) y).putFloat((float) z);
            b.put((byte) (argb >> 16)).put((byte) (argb >> 8)).put((byte) argb).put((byte) (argb >>> 24));
        }

        private static ByteBuffer grow(ByteBuffer b) {
            b.flip();
            return allocate(b.capacity() * 2).put(b);
        }

        public Mesh build() {
            int o = opaque.position(), t = blended.position();
            if (o + t == 0) return null;
            ByteBuffer out = allocate(o + t);
            out.put(opaque.flip()).put(blended.flip()).flip();
            clear();
            return new Mesh(out, o / QUAD_BYTES, t / QUAD_BYTES);
        }
    }
}
