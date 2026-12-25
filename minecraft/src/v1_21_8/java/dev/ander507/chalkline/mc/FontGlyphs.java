package dev.ander507.chalkline.mc;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** Takes text apart into the font's own quads, so that it can be drawn together with everything else. */
final class FontGlyphs {
    private static final int LIGHT = 0x00F000F0;

    private interface Quads {
        void render(VertexConsumer out);
    }

    /** @param page the font texture, as {@link Gpu} wants it */
    record Glyph(Object page, Quads quads) {
        void render(VertexConsumer out) {
            quads.render(out);
        }
    }

    private FontGlyphs() { }

    static void collect(Font font, String s, float x, float y, int color, boolean shadow, Matrix4f at, List<Glyph> out) {
        // Literal characters only, nothing typed by the player is interpreted
        font.prepareText(FormattedCharSequence.forward(s, Style.EMPTY), x, y, color, shadow, 0).visit(new Font.GlyphVisitor() {
            @Override
            public void acceptGlyph(BakedGlyph.GlyphInstance g) {
                out.add(new Glyph(g.glyph().textureView(), v -> g.glyph().renderChar(g, at, v, LIGHT, true)));
            }

            @Override
            public void acceptEffect(BakedGlyph glyph, BakedGlyph.Effect effect) {
                out.add(new Glyph(glyph.textureView(), v -> glyph.renderEffect(effect, at, v, LIGHT, true)));
            }
        });
    }
}
