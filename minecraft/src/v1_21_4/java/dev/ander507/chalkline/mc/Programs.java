package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CompiledShaderProgram;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.ShaderProgram;
import net.minecraft.resources.ResourceLocation;

/** Chalkline's shaders. The game compiles them when they are first asked for, and again after resources are reloaded. */
final class Programs {
    private static final ShaderProgram MARKS = program("mark"), LABELS = program("label");

    private Programs() { }

    private static ShaderProgram program(String name) {
        return new ShaderProgram(ResourceLocation.fromNamespaceAndPath("chalkline", "core/" + name), DefaultVertexFormat.POSITION_COLOR_TEX_LIGHTMAP, ShaderDefines.EMPTY);
    }

    /** Null when it does not compile; the game writes the reason to the log. */
    static CompiledShaderProgram marks() {
        return Minecraft.getInstance().getShaderManager().getProgram(MARKS);
    }

    static CompiledShaderProgram labels() {
        return Minecraft.getInstance().getShaderManager().getProgram(LABELS);
    }
}
