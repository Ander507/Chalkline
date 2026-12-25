package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.buffers.BufferUsage;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ander507.chalkline.geom.GpuMesh;
import dev.ander507.chalkline.geom.Scene;
import java.nio.ByteBuffer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CompiledShaderProgram;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;

/** Everything that talks to the graphics API, which is rewritten in almost every Minecraft version. */
public final class Gpu {
    /** Where to draw: always the target that is bound, which is the main one. */
    public record Target() { }

    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("chalkline", "textures/mark/atlas.png");

    private static final class Uploaded implements GpuMesh {
        private VertexBuffer buffer;

        Uploaded(VertexBuffer buffer) {
            this.buffer = buffer;
        }

        @Override
        public void close() {
            if (buffer != null) buffer.close();
            buffer = null;
        }
    }

    private int atlas;

    /** Vertices in the format POSITION_COLOR_TEX_LIGHTMAP, four per quad. */
    static GpuMesh upload(String name, ByteBuffer data) {
        VertexFormat format = DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP;
        int bytes = data.remaining(), vertices = bytes / format.getVertexSize();
        VertexBuffer buffer = new VertexBuffer(BufferUsage.STATIC_WRITE);
        try (ByteBufferBuilder memory = new ByteBufferBuilder(bytes)) {
            MemoryUtil.memCopy(MemoryUtil.memAddress(data), memory.reserve(bytes), bytes);
            buffer.bind();
            // Uploading also frees the copy
            buffer.upload(new MeshData(memory.build(), new MeshData.DrawState(format, vertices, vertices / 4 * 6,
                    VertexFormat.Mode.QUADS, VertexFormat.IndexType.least(vertices))));
            VertexBuffer.unbind();
        }
        return new Uploaded(buffer);
    }

    void prepare(int quads) {
        atlas = Minecraft.getInstance().getTextureManager().getTexture(ATLAS).getId(); // The first call uploads it
    }

    /** Tested against the world. Only labels write depth, so water and clouds behind one stay behind it. */
    private static void begin(CompiledShaderProgram program, boolean writeDepth, int texture) {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(writeDepth);
        RenderSystem.setShaderTexture(0, texture);
        apply(program);
    }

    private static void apply(CompiledShaderProgram program) {
        program.setDefaultUniforms(VertexFormat.Mode.QUADS, RenderSystem.getModelViewMatrix(), RenderSystem.getProjectionMatrix(), Minecraft.getInstance().getWindow());
        program.apply();
    }

    private static void end(CompiledShaderProgram program) {
        VertexBuffer.unbind();
        program.clear();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** The index buffer is shared with the game and may have grown since the upload, so its type is asked for each time. */
    private static void quads(int first, int count) {
        VertexFormat.IndexType type = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS).type();
        GlStateManager._drawElements(GL11.GL_TRIANGLES, count * 6, type.asGLType, (long) first * 6 * type.bytes);
    }

    /** One draw call per visible cell. */
    void marks(Target target, List<Scene.Draw> draws, Vec3 camera, Matrix4f settings) {
        CompiledShaderProgram program = Programs.marks();
        if (program == null) return;
        program.safeGetUniform("MarkSettings").set(settings);
        begin(program, false, atlas);
        Matrix4f view = new Matrix4f();
        for (Scene.Draw draw : draws) {
            VertexBuffer buffer = ((Uploaded) draw.mesh()).buffer;
            if (buffer == null) continue;
            // Positions are relative to the cell, so large coordinates lose no precision
            view.set(RenderSystem.getModelViewMatrix()).translate(
                    (float) (draw.x() - camera.x), (float) (draw.y() - camera.y), (float) (draw.z() - camera.z));
            if (program.getUniform("MarkView") != null) {
                program.getUniform("MarkView").set(view);
                program.getUniform("MarkView").upload();
            }
            buffer.bind();
            quads(0, draw.quads());
        }
        end(program);
    }

    void labels(Target target, GpuMesh mesh, List<LabelRenderer.Batch> batches, Matrix4f settings) {
        CompiledShaderProgram program = Programs.labels();
        if (program == null) return;
        begin(program, true, atlas);
        ((Uploaded) mesh).buffer.bind();
        for (LabelRenderer.Batch b : batches) {
            // Everything here is made of whole pixels, which the atlas sampler keeps sharp
            RenderSystem.setShaderTexture(0, b.page() == null ? atlas : (Integer) b.page());
            apply(program);
            quads(b.firstQuad(), b.quads());
        }
        end(program);
    }

    /** Lets what is drawn next in the interface cover everything before it. */
    static void clearDepth() {
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT);
    }

    /** Nothing to tell Iris here: it only asks about the pipelines of newer versions. */
    static void registerWithIris() { }
}
