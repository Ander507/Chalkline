package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.ander507.chalkline.geom.GpuMesh;
import dev.ander507.chalkline.geom.Mesh;
import dev.ander507.chalkline.geom.Scene;
import dev.ander507.chalkline.geom.WaypointLayer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.LoggerFactory;

/**
 * Draws the {@link Scene} into the world with the ordinary depth test: marks behind walls stay hidden. Loaders call
 * {@link #collect} while the frame's draw calls are gathered and {@link #draw} inside the main render pass, after solid
 * terrain and entities and before translucent terrain, so water and glass tint what is behind them.
 */
public final class WorldRenderer implements Scene.Uploader {
    /** Blocks per font pixel at label scale 1. */
    private static final float TEXT_UNIT = 0.025f;
    private static final int FULL_BRIGHT = 0x00F000F0;

    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath("chalkline", "textures/mark/atlas.png");

    public static final RenderPipeline MARKS = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withLocation(Identifier.fromNamespaceAndPath("chalkline", "pipeline/marks"))
            .withVertexShader(Identifier.fromNamespaceAndPath("chalkline", "core/mark"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("chalkline", "core/mark"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            // Depth is reversed: nearer is greater. Marks are tested against the world but leave no depth of their own
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();

    /** Waypoint labels. They write depth, so water and clouds behind one stay behind it. */
    public static final RenderPipeline LABELS = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withLocation(Identifier.fromNamespaceAndPath("chalkline", "pipeline/labels"))
            .withVertexShader(Identifier.fromNamespaceAndPath("chalkline", "core/label"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("chalkline", "core/label"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .withCull(false)
            .build();

    private static final class Uploaded implements GpuMesh {
        private GpuBuffer buffer;

        Uploaded(GpuBuffer buffer) {
            this.buffer = buffer;
        }

        @Override
        public void close() {
            if (buffer != null) buffer.close();
            buffer = null;
        }
    }

    /** Read by the mark shader in place of a texture matrix: thickness, contrast, time, symbol range; fade start and end. */
    private final Matrix4f settings = new Matrix4f();
    private static final Vector4f WHITE = new Vector4f(1, 1, 1, 1);
    private final Vector3f noOffset = new Vector3f();
    private List<Scene.Draw> draws = List.of();
    private Vec3 camera = Vec3.ZERO;
    private int indices;
    private boolean irisChecked;
    private boolean failed;
    private TextureHandle atlas;
    private final LabelRenderer waypoints = new LabelRenderer();
    private int waypointIndices;

    @Override
    public GpuMesh upload(Mesh mesh) {
        return new Uploaded(RenderSystem.getDevice().createBuffer(() -> "Chalkline cell", GpuBuffer.USAGE_VERTEX, mesh.data()));
    }

    /** Builds this frame's geometry and submits the labels. Must run outside any render pass. */
    public void collect(CameraRenderState state, PoseStack pose, SubmitNodeCollector collector) {
        draws = List.of();
        indices = waypointIndices = 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ChalklineClient.get() == null) return;
        if (!irisChecked) {
            irisChecked = true;
            IrisSupport.assign(MARKS);
            IrisSupport.assign(LABELS);
        }
        FrameSource frames = ChalklineClient.get().frames();
        camera = state.pos;
        Vector3f look = state.orientation.transform(new Vector3f(0, 0, -1));
        // Half the diagonal field of view from the projection, with room for view bobbing and sprinting
        double tanX = 1 / Math.max(0.05, Math.abs(state.projectionMatrix.m00()));
        double tanY = 1 / Math.max(0.05, Math.abs(state.projectionMatrix.m11()));
        double halfAngle = Math.atan(Math.sqrt(tanX * tanX + tanY * tanY)) + 0.1;
        frames.prepare(GameCalls.dimension(mc.level), camera.x, camera.y, camera.z, look.x, look.y, look.z, halfAngle, this);

        draws = frames.scene().draws();
        int quads = 0;
        for (int i = 0; i < draws.size(); i++) {
            quads = Math.max(quads, draws.get(i).quads());
        }
        indices = quads * 6;
        Vector3f right = state.orientation.transform(new Vector3f(1, 0, 0)), up = state.orientation.transform(new Vector3f(0, 1, 0));
        waypointIndices = 6 * waypoints.build(frames.waypoints(GameCalls.dimension(mc.level), new WaypointLayer.Camera(camera.x, camera.y, camera.z,
                right.x, right.y, right.z, up.x, up.y, up.z, look.x, look.y, look.z, tanX, tanY, mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                mc.options.getEffectiveRenderDistance() * 24.0), mc.font::width), mc.font, state.orientation);

        // Neither growing the shared index buffer nor loading a texture is allowed once a pass is open
        if (indices + waypointIndices > 0) {
            RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(Math.max(indices, waypointIndices));
            atlas = mc.getTextureManager().getTexture(ATLAS); // The first call uploads it
        }

        Scene.Options o = frames.scene().options();
        if (o != null) {
            float end = o.range();
            settings.m00((float) o.lineWidth()).m01(o.contrast() ? 1 : 0).m02(o.still() ? 0 : System.nanoTime() / 1_000_000L % 1_000_000L / 1000f).m03(o.symbolRange())
                    .m10(end * (float) Math.min(o.fadeStart(), 0.98)).m11(end);
        }

        labels(mc.font, frames.scene().labels(), state, pose, collector);
    }

    private void labels(Font font, List<Scene.Label> labels, CameraRenderState state, PoseStack pose, SubmitNodeCollector collector) {
        for (int i = 0; i < labels.size(); i++) {
            Scene.Label label = labels.get(i);
            // Literal characters only, nothing typed by the player is interpreted
            FormattedCharSequence text = FormattedCharSequence.forward(label.text(), Style.EMPTY);
            int color = faded(label.color(), label.alpha());
            if ((color >>> 24) < 8) continue; // The font treats almost invisible colours as opaque
            float scale = TEXT_UNIT * label.scale();
            pose.pushPose();
            pose.translate(label.x() - camera.x, label.y() - camera.y, label.z() - camera.z);
            pose.rotate(state.orientation);
            pose.scale(scale, -scale, scale);
            // Never see-through: NORMAL is depth tested
            collector.submitText(pose, -font.width(text) / 2f, -font.lineHeight / 2f, text, label.shadow(), Font.DisplayMode.NORMAL,
                    FULL_BRIGHT, color, faded(label.background(), label.alpha()), 0);
            pose.popPose();
        }
    }

    private static int faded(int argb, float alpha) {
        return Math.round((argb >>> 24) * Math.max(0, Math.min(1, alpha))) << 24 | (argb & 0xFFFFFF);
    }

    /** Draws the meshes into the open main pass: one call per visible cell, one pipeline, one texture. */
    public void draw(RenderPass pass) {
        drawMarks(pass);
        drawWaypoints(pass);
    }

    private void drawWaypoints(RenderPass pass) {
        if (waypointIndices == 0) return;
        CompiledRenderPipeline pipeline = compiled(LABELS, pass);
        if (pipeline == null) return;
        RenderSystem.AutoStorageIndexBuffer sequential = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), WHITE, noOffset, settings));
        pass.setIndexBuffer(sequential.getBuffer(), sequential.type());
        pass.setVertexBuffer(0, waypoints.buffer().slice());
        for (LabelRenderer.Batch b : waypoints.batches()) {
            // Everything here is made of whole pixels, which the atlas sampler keeps sharp
            pass.setUniform("Sampler0", b.texture() == null ? atlas.textureView() : b.texture(), atlas.sampler());
            pass.drawIndexed(b.quads() * 6, 1, 0, b.firstQuad() * 4, 0);
        }
    }

    /** A broken driver or resource pack must not take the game down. */
    private CompiledRenderPipeline compiled(RenderPipeline wanted, RenderPass pass) {
        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(wanted, pass.activeSubpass());
        if (pipeline == null) {
            if (!failed) LoggerFactory.getLogger("Chalkline").error("A Chalkline shader did not load; its marks are not drawn");
            failed = true;
        }
        return pipeline;
    }

    private void drawMarks(RenderPass pass) {
        if (indices == 0) return;
        CompiledRenderPipeline pipeline = compiled(MARKS, pass);
        if (pipeline == null) return;
        RenderSystem.AutoStorageIndexBuffer sequential = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        boolean bound = false;
        for (int i = 0; i < draws.size(); i++) {
            Scene.Draw draw = draws.get(i);
            GpuBuffer buffer = ((Uploaded) draw.mesh()).buffer;
            if (buffer == null) continue;
            if (!bound) {
                bound = true;
                pass.setPipeline(pipeline);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("Sampler0", atlas.textureView(), atlas.sampler());
                pass.setIndexBuffer(sequential.getBuffer(), sequential.type());
            }
            // Positions are relative to the cell, so large coordinates lose no precision
            Matrix4f modelView = RenderSystem.getModelViewMatrixCopy().translate(
                    (float) (draw.x() - camera.x), (float) (draw.y() - camera.y), (float) (draw.z() - camera.z));
            pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(modelView, WHITE, noOffset, settings));
            pass.setVertexBuffer(0, buffer.slice());
            pass.drawIndexed(draw.quads() * 6, 1, 0, 0, 0);
        }
    }
}
