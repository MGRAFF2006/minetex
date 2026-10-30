package dev.minetex.client;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.SheetGlyphInfo;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;

/** Minecraft 1.19 and later: glyph metrics also expose a bake callback. */
final class FormulaGlyphInfo {
    private FormulaGlyphInfo() {}

    static GlyphInfo create(float advance, Supplier<BakedGlyph> glyph) {
        return new GlyphInfo() {
            @Override
            public float getAdvance() {
                return advance;
            }

            @Override
            public BakedGlyph bake(Function<SheetGlyphInfo, BakedGlyph> stitch) {
                return glyph.get();
            }
        };
    }
}
