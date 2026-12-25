package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.geom.Scene;

/**
 * Where the world renderer gets its geometry. Normally the mod itself; the development-only visual tests swap in
 * their own.
 */
public interface FrameSource {
    void prepare(String dimension, double x, double y, double z, double dx, double dy, double dz, double halfAngle, Scene.Uploader uploader);

    Scene scene();
}
