package dev.ander507.chalkline.selftest;

import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.geom.WaypointLayer;
import dev.ander507.chalkline.mc.FrameSource;
import java.util.function.ToIntFunction;

/** Passes everything on to the mod and measures the time between frames and the time spent on waypoint layout. */
final class TimedFrames implements FrameSource {
    final FrameSource inner;
    long[] times = new long[0];
    int count;
    long layout;
    private long last;

    TimedFrames(FrameSource inner) {
        this.inner = inner;
    }

    void start() {
        times = new long[200_000];
        count = 0;
        layout = 0;
    }

    @Override
    public void prepare(String dimension, double x, double y, double z, double dx, double dy, double dz, double halfAngle, Scene.Uploader uploader) {
        long now = System.nanoTime();
        if (last != 0 && count < times.length) times[count++] = now - last;
        last = now;
        inner.prepare(dimension, x, y, z, dx, dy, dz, halfAngle, uploader);
    }

    @Override
    public Scene scene() {
        return inner.scene();
    }

    @Override
    public WaypointLayer waypoints(String dimension, WaypointLayer.Camera camera, ToIntFunction<String> measure) {
        long before = System.nanoTime();
        WaypointLayer l = inner.waypoints(dimension, camera, measure);
        layout += System.nanoTime() - before;
        return l;
    }
}
