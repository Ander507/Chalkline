package dev.ander507.chalkline.geom;

import dev.ander507.chalkline.model.Face;

/** Round and diamond shapes that the shader draws inside a square. */
final class Shapes {
    static final int DOT = 0, WAYPOINT = 5;

    private Shapes() { }

    static void quad(Mesh.Builder out, Face f, double x, double y, double z, double r, int id, int c) {
        out.quad(Mesh.SHAPE, c);
        for (int i = 0; i < 4; i++) {
            double u = i < 2 ? -r : r, v = i == 1 || i == 2 ? r : -r;
            out.vertex(x + (f.dx == 0 ? u : 0), y + (f.dy != 0 ? 0 : f.dx != 0 ? u : v), z + (f.dz == 0 ? v : 0), i < 2 ? -1 : 1, i == 1 || i == 2 ? 1 : -1, id, 0);
        }
    }
}
