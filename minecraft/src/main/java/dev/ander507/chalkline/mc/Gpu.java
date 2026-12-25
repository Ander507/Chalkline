package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.ander507.chalkline.geom.GpuMesh;
import dev.ander507.chalkline.geom.Scene;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.LoggerFactory;

/** Everything that talks to the graphics API, which is rewritten in almost every Minecraft version. */
public final class Gpu {
    /** Where to draw: the open main pass. */
    public record Target(RenderPass pass) { }

    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath("chalkline", "textures/mark/atlas.png");

    /** Tested against the world but without depth of their own. */
    public static final RenderPipeline MARKS = pipeline("mark", false);
    /** Labels write depth, so water and clouds behind one stay behind it. */
    public static final RenderPipeline LABELS = pipeline("label", true);

    private static RenderPipeline pipeline(String name, boolean writeDepth) {
        return RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.FOG)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                .withLocation(Identifier.fromNamespaceAndPath("chalkline", "pipeline/" + name))
                .withVertexShader(Identifier.fromNamespaceAndPath("chalkline", "core/" + name))
                .withFragmentShader(Identifier.fromNamespaceAndPath("chalkline", "core/" + name))
                .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                // Depth is reversed: nearer is greater
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, writeDepth))
                .withCull(false)
                .build();
    }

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

    private static final Vector4f WHITE = new Vector4f(1, 1, 1, 1);
    private final Vector3f noOffset = new Vector3f();
    private TextureHandle atlas;
    private boolean failed;

    /** Vertices in the format POSITION_COLOR_TEX_LIGHTMAP, four per quad. */
    static GpuMesh upload(String name, ByteBuffer data) {
        return new Uploaded(RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_VERTEX, data));
    }

    /** Before the pass opens: growing the shared index buffer or loading a texture is not allowed inside one. */
    void prepare(int quads) {
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(quads * 6);
        atlas = Minecraft.getInstance().getTextureManager().getTexture(ATLAS); // The first call uploads it
    }

    /** A broken driver or resource pack must not take the game down. */
    private boolean begin(RenderPass pass, RenderPipeline wanted) {
        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(wanted, pass.activeSubpass());
        if (pipeline == null) {
            if (!failed) LoggerFactory.getLogger("Chalkline").error("A Chalkline shader did not load; its marks are not drawn");
            failed = true;
            return false;
        }
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        RenderSystem.AutoStorageIndexBuffer sequential = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        pass.setIndexBuffer(sequential.getBuffer(), sequential.type());
        return true;
    }

    /** One draw call per visible cell. The settings take the place of a texture matrix. */
    void marks(Target target, List<Scene.Draw> draws, Vec3 camera, Matrix4f settings) {
        RenderPass pass = target.pass();
        if (!begin(pass, MARKS)) return;
        pass.setUniform("Sampler0", atlas.textureView(), atlas.sampler());
        for (int i = 0; i < draws.size(); i++) {
            Scene.Draw draw = draws.get(i);
            GpuBuffer buffer = ((Uploaded) draw.mesh()).buffer;
            if (buffer == null) continue;
            // Positions are relative to the cell, so large coordinates lose no precision
            Matrix4f modelView = RenderSystem.getModelViewMatrixCopy().translate(
                    (float) (draw.x() - camera.x), (float) (draw.y() - camera.y), (float) (draw.z() - camera.z));
            pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(modelView, WHITE, noOffset, settings));
            pass.setVertexBuffer(0, buffer.slice());
            pass.drawIndexed(draw.quads() * 6, 1, 0, 0, 0);
        }
    }

    void labels(Target target, GpuMesh mesh, List<LabelRenderer.Batch> batches, Matrix4f settings) {
        RenderPass pass = target.pass();
        if (!begin(pass, LABELS)) return;
        pass.setUniform("DynamicTransforms", RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy(), WHITE, noOffset, settings));
        pass.setVertexBuffer(0, ((Uploaded) mesh).buffer.slice());
        for (LabelRenderer.Batch b : batches) {
            // Everything here is made of whole pixels, which the atlas sampler keeps sharp
            pass.setUniform("Sampler0", b.page() == null ? atlas.textureView() : (GpuTextureView) b.page(), atlas.sampler());
            pass.drawIndexed(b.quads() * 6, 1, 0, b.firstQuad() * 4, 0);
        }
    }

    static void registerWithIris() {
        IrisSupport.assign(MARKS);
        IrisSupport.assign(LABELS);
    }
}
