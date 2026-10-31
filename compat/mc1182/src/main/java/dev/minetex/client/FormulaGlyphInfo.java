package dev.minetex.client;

import com.mojang.blaze3d.font.GlyphInfo;
import java.util.function.Supplier;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;

/** Minecraft 1.18.2 and earlier: GlyphInfo contains CPU metrics only. */
final class FormulaGlyphInfo {
    private FormulaGlyphInfo() {}

    static GlyphInfo create(float advance, Supplier<BakedGlyph> glyph) {
        return new GlyphInfo() {
            @Override
            public float getAdvance() {
                return advance;
            }
        };
    }
}
