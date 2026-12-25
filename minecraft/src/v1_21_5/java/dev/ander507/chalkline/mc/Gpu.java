package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.BufferType;
import com.mojang.blaze3d.buffers.BufferUsage;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.ander507.chalkline.geom.GpuMesh;
import dev.ander507.chalkline.geom.Scene;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Everything that talks to the graphics API, which is rewritten in almost every Minecraft version. */
public final class Gpu {
    /** Where to draw: always the main target, in a pass of our own. */
    public record Target() { }

    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("chalkline", "textures/mark/atlas.png");

    /** Tested against the world but without depth of their own. */
    public static final RenderPipeline MARKS = pipeline("mark", false);
    /** Labels write depth, so water and clouds behind one stay behind it. */
    public static final RenderPipeline LABELS = pipeline("label", true);

    private static RenderPipeline pipeline(String name, boolean writeDepth) {
        RenderPipeline.Builder builder = RenderPipeline.builder().withUniform("ProjMat", UniformType.MATRIX4X4);
        // Minecraft sets those it knows before each draw, so the marks use names of their own
        if (writeDepth) {
            builder.withUniform("ModelViewMat", UniformType.MATRIX4X4);
        } else {
            builder.withUniform("MarkView", UniformType.MATRIX4X4).withUniform("MarkSettings", UniformType.MATRIX4X4)
                    .withUniform("ScreenSize", UniformType.VEC2).withUniform("FogStart", UniformType.FLOAT)
                    .withUniform("FogEnd", UniformType.FLOAT).withUniform("FogShape", UniformType.INT);
        }
        return builder
                .withSampler("Sampler0")
                .withLocation(ResourceLocation.fromNamespaceAndPath("chalkline", "pipeline/" + name))
                .withVertexShader(ResourceLocation.fromNamespaceAndPath("chalkline", "core/" + name))
                .withFragmentShader(ResourceLocation.fromNamespaceAndPath("chalkline", "core/" + name))
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, VertexFormat.Mode.QUADS)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(writeDepth)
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

    private AbstractTexture atlas;

    /** Vertices in the format POSITION_COLOR_TEX_LIGHTMAP, four per quad. */
    static GpuMesh upload(String name, ByteBuffer data) {
        return new Uploaded(RenderSystem.getDevice().createBuffer(() -> name, BufferType.VERTICES, BufferUsage.STATIC_WRITE, data));
    }

    /** Before the pass opens: loading a texture is not allowed inside one. */
    void prepare(int quads) {
        atlas = Minecraft.getInstance().getTextureManager().getTexture(ATLAS); // The first call uploads it
    }

    private RenderPass begin(RenderPipeline pipeline, int quads) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                main.getColorTexture(), OptionalInt.empty(), main.getDepthTexture(), OptionalDouble.empty());
        pass.setPipeline(pipeline);
        RenderSystem.AutoStorageIndexBuffer sequential = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        pass.setIndexBuffer(sequential.getBuffer(quads * 6), sequential.type());
        return pass;
    }

    /** One draw call per visible cell. */
    void marks(Target target, List<Scene.Draw> draws, Vec3 camera, Matrix4f settings) {
        int most = 0;
        for (Scene.Draw draw : draws) most = Math.max(most, draw.quads());
        try (RenderPass pass = begin(MARKS, most)) {
            pass.bindSampler("Sampler0", atlas.getTexture());
            pass.setUniform("MarkSettings", settings);
            Matrix4f view = new Matrix4f();
            for (Scene.Draw draw : draws) {
                GpuBuffer buffer = ((Uploaded) draw.mesh()).buffer;
                if (buffer == null) continue;
                // Positions are relative to the cell, so large coordinates lose no precision
                pass.setUniform("MarkView", view.set(RenderSystem.getModelViewMatrix()).translate(
                        (float) (draw.x() - camera.x), (float) (draw.y() - camera.y), (float) (draw.z() - camera.z)));
                pass.setVertexBuffer(0, buffer);
                pass.drawIndexed(0, draw.quads() * 6);
            }
        }
    }

    void labels(Target target, GpuMesh mesh, List<LabelRenderer.Batch> batches, Matrix4f settings) {
        int all = 0;
        for (LabelRenderer.Batch b : batches) all = Math.max(all, b.firstQuad() + b.quads());
        try (RenderPass pass = begin(LABELS, all)) {
            pass.setVertexBuffer(0, ((Uploaded) mesh).buffer);
            for (LabelRenderer.Batch b : batches) {
                // Everything here is made of whole pixels, which the atlas sampler keeps sharp
                pass.bindSampler("Sampler0", b.page() == null ? atlas.getTexture() : (GpuTexture) b.page());
                pass.drawIndexed(b.firstQuad() * 6, b.quads() * 6);
            }
        }
    }

    /** Lets what is drawn next in the interface cover everything before it. */
    static void clearDepth() {
        RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(Minecraft.getInstance().getMainRenderTarget().getDepthTexture(), 1);
    }

    static void registerWithIris() {
        IrisSupport.assign(MARKS);
        IrisSupport.assign(LABELS);
    }
}
