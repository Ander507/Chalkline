package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.geom.WaypointLayer;
import java.util.function.ToIntFunction;

/**
 * Where the world renderer gets its geometry. Normally the mod itself; the development-only visual tests swap in
 * their own.
 */
public interface FrameSource {
    void prepare(String dimension, double x, double y, double z, double dx, double dy, double dz, double halfAngle, Scene.Uploader uploader);

    Scene scene();

    /** Lays out this frame's waypoint labels; null when there are none to draw. */
    default WaypointLayer waypoints(String dimension, WaypointLayer.Camera camera, ToIntFunction<String> measure) {
        return null;
    }
}
