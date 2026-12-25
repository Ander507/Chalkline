package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.ander507.chalkline.geom.GpuMesh;
import dev.ander507.chalkline.geom.Scene;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.DynamicUniforms;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Everything that talks to the graphics API, which is rewritten in almost every Minecraft version. */
public final class Gpu {
    /** Where to draw: always the main target, in a pass of our own. */
    public record Target() { }

    private static final Identifier ATLAS = Identifier.fromNamespaceAndPath("chalkline", "textures/mark/atlas.png");

    /** Tested against the world but without depth of their own. */
    public static final RenderPipeline MARKS = pipeline("mark", false);
    /** Labels write depth, so water and clouds behind one stay behind it. */
    public static final RenderPipeline LABELS = pipeline("label", true);

    private static RenderPipeline pipeline(String name, boolean writeDepth) {
        return RenderPipeline.builder()
                .withUniform("Globals", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Fog", UniformType.UNIFORM_BUFFER)
                .withSampler("Sampler0")
                .withLocation(Identifier.fromNamespaceAndPath("chalkline", "pipeline/" + name))
                .withVertexShader(Identifier.fromNamespaceAndPath("chalkline", "core/" + name))
                .withFragmentShader(Identifier.fromNamespaceAndPath("chalkline", "core/" + name))
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, writeDepth))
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
    private AbstractTexture atlas;

    /** Vertices in the format POSITION_COLOR_TEX_LIGHTMAP, four per quad. */
    static GpuMesh upload(String name, ByteBuffer data) {
        return new Uploaded(RenderSystem.getDevice().createBuffer(() -> name, GpuBuffer.USAGE_VERTEX, data));
    }

    /** Before the pass opens: loading a texture is not allowed inside one. */
    void prepare(int quads) {
        atlas = Minecraft.getInstance().getTextureManager().getTexture(ATLAS); // The first call uploads it
    }

    private RenderPass begin(RenderPipeline pipeline, int quads) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Chalkline",
                main.getColorTextureView(), OptionalInt.empty(), main.getDepthTextureView(), OptionalDouble.empty());
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        RenderSystem.AutoStorageIndexBuffer sequential = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        pass.setIndexBuffer(sequential.getBuffer(quads * 6), sequential.type());
        return pass;
    }

    /** One draw call per visible cell. The settings take the place of a texture matrix. */
    void marks(Target target, List<Scene.Draw> draws, Vec3 camera, Matrix4f settings) {
        // Uniforms are written before the pass opens. Positions are relative to the cell, so large coordinates lose no precision
        DynamicUniforms.Transform[] transforms = new DynamicUniforms.Transform[draws.size()];
        int most = 0;
        for (int i = 0; i < transforms.length; i++) {
            Scene.Draw draw = draws.get(i);
            Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).translate(
                    (float) (draw.x() - camera.x), (float) (draw.y() - camera.y), (float) (draw.z() - camera.z));
            transforms[i] = new DynamicUniforms.Transform(modelView, WHITE, noOffset, settings);
            most = Math.max(most, draw.quads());
        }
        GpuBufferSlice[] uniforms = RenderSystem.getDynamicUniforms().writeTransforms(transforms);
        try (RenderPass pass = begin(MARKS, most)) {
            pass.bindTexture("Sampler0", atlas.getTextureView(), atlas.getSampler());
            for (int i = 0; i < transforms.length; i++) {
                GpuBuffer buffer = ((Uploaded) draws.get(i).mesh()).buffer;
                if (buffer == null) continue;
                pass.setUniform("DynamicTransforms", uniforms[i]);
                pass.setVertexBuffer(0, buffer);
                pass.drawIndexed(0, 0, draws.get(i).quads() * 6, 1);
            }
        }
    }

    void labels(Target target, GpuMesh mesh, List<LabelRenderer.Batch> batches, Matrix4f settings) {
        GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(RenderSystem.getModelViewMatrix()), WHITE, noOffset, settings);
        int most = 0;
        for (LabelRenderer.Batch b : batches) most = Math.max(most, b.quads());
        try (RenderPass pass = begin(LABELS, most)) {
            pass.setUniform("DynamicTransforms", uniforms);
            pass.setVertexBuffer(0, ((Uploaded) mesh).buffer);
            for (LabelRenderer.Batch b : batches) {
                // Everything here is made of whole pixels, which the atlas sampler keeps sharp
                pass.bindTexture("Sampler0", b.page() == null ? atlas.getTextureView() : (GpuTextureView) b.page(), atlas.getSampler());
                pass.drawIndexed(b.firstQuad() * 4, 0, b.quads() * 6, 1);
            }
        }
    }

    static void registerWithIris() {
        IrisSupport.assign(MARKS);
        IrisSupport.assign(LABELS);
    }
}
