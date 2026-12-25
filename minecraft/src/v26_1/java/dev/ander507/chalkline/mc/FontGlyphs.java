package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** Takes text apart into the font's own quads, so that it can be drawn together with everything else. */
final class FontGlyphs {
    private static final int LIGHT = 0x00F000F0;

    /** @param page the font texture, as {@link Gpu} wants it */
    record Glyph(Object page, TextRenderable quads, Matrix4f at) {
        void render(VertexConsumer out) {
            quads.render(at, out, LIGHT, true);
        }
    }

    private FontGlyphs() { }

    static void collect(Font font, String s, float x, float y, int color, boolean shadow, Matrix4f at, List<Glyph> out) {
        // Literal characters only, nothing typed by the player is interpreted
        font.prepareText(FormattedCharSequence.forward(s, Style.EMPTY), x, y, color, shadow, false, 0).visit(new Font.GlyphVisitor() {
            @Override
            public void acceptGlyph(TextRenderable.Styled t) {
                out.add(new Glyph(t.textureView(), t, at));
            }

            @Override
            public void acceptEffect(TextRenderable t) {
                out.add(new Glyph(t.textureView(), t, at));
            }
        });
    }
}
