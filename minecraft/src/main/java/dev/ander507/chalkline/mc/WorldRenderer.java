package dev.ander507.chalkline.mc;

import dev.ander507.chalkline.geom.GpuMesh;
import dev.ander507.chalkline.geom.Mesh;
import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.geom.WaypointLayer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the {@link Scene} into the world with the ordinary depth test: marks behind walls stay hidden. Loaders call
 * {@link #collect} before the main pass is open and {@link #draw} after solid terrain and entities and before translucent
 * terrain, so water and glass tint what is behind them. Where the game has one pass per step, both follow each other.
 */
public final class WorldRenderer implements Scene.Uploader {
    private final Gpu gpu = new Gpu();
    private final LabelRenderer labels = new LabelRenderer();
    /** Read by the mark shader in place of a texture matrix: thickness, contrast, time, symbol range; fade start and end. */
    private final Matrix4f settings = new Matrix4f();
    private List<Scene.Draw> draws = List.of();
    private Vec3 camera = Vec3.ZERO;
    private int markQuads, labelQuads;
    private boolean irisChecked;

    @Override
    public GpuMesh upload(Mesh mesh) {
        return Gpu.upload("Chalkline cell", mesh.data());
    }

    /** Builds this frame's geometry. */
    public void collect(Vec3 position, Quaternionf orientation, Matrix4f projection) {
        draws = List.of();
        markQuads = labelQuads = 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ChalklineClient.get() == null) return;
        if (!irisChecked) {
            irisChecked = true;
            Gpu.registerWithIris();
        }
        FrameSource frames = ChalklineClient.get().frames();
        camera = position;
        Vector3f look = orientation.transform(new Vector3f(0, 0, -1));
        // Half the diagonal field of view from the projection, with room for view bobbing and sprinting
        double tanX = 1 / Math.max(0.05, Math.abs(projection.m00()));
        double tanY = 1 / Math.max(0.05, Math.abs(projection.m11()));
        double halfAngle = Math.atan(Math.sqrt(tanX * tanX + tanY * tanY)) + 0.1;
        String dimension = GameCalls.dimension(mc.level);
        frames.prepare(dimension, camera.x, camera.y, camera.z, look.x, look.y, look.z, halfAngle, this);

        draws = frames.scene().draws();
        for (int i = 0; i < draws.size(); i++) {
            markQuads = Math.max(markQuads, draws.get(i).quads());
        }
        Vector3f right = orientation.transform(new Vector3f(1, 0, 0)), up = orientation.transform(new Vector3f(0, 1, 0));
        WaypointLayer layer = frames.waypoints(dimension, new WaypointLayer.Camera(camera.x, camera.y, camera.z,
                right.x, right.y, right.z, up.x, up.y, up.z, look.x, look.y, look.z, tanX, tanY, mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                mc.options.getEffectiveRenderDistance() * 24.0), mc.font::width);
        labelQuads = labels.build(layer, frames.scene().labels(), camera, mc.font, orientation);
        if (markQuads + labelQuads > 0) gpu.prepare(Math.max(markQuads, labelQuads));

        Scene.Options o = frames.scene().options();
        if (o != null) {
            float end = o.range();
            settings.m00((float) o.lineWidth()).m01(o.contrast() ? 1 : 0).m02(o.still() ? 0 : System.nanoTime() / 1_000_000L % 1_000_000L / 1000f).m03(o.symbolRange())
                    .m10(end * (float) Math.min(o.fadeStart(), 0.98)).m11(end);
        }
    }

    /** One call per visible cell, then one per texture used by labels. */
    public void draw(Gpu.Target target) {
        if (markQuads > 0) gpu.marks(target, draws, camera, settings);
        if (labelQuads > 0) gpu.labels(target, labels.mesh(), labels.batches(), settings);
    }
}
