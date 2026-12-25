package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

/** Chalkline's shaders. The loader compiles them with the game's own and hands them over, also after a reload. */
public final class Programs {
    public static final ResourceLocation MARK = ResourceLocation.fromNamespaceAndPath("chalkline", "mark");
    public static final ResourceLocation LABEL = ResourceLocation.fromNamespaceAndPath("chalkline", "label");
    public static final VertexFormat FORMAT = DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP;

    private static ShaderInstance marks, labels;

    private Programs() { }

    public static void setMarks(ShaderInstance program) {
        marks = program;
    }

    public static void setLabels(ShaderInstance program) {
        labels = program;
    }

    static ShaderInstance marks() {
        return marks;
    }

    static ShaderInstance labels() {
        return labels;
    }
}
