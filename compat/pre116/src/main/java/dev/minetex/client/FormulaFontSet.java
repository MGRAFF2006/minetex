package dev.minetex.client;

import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;

/** Minecraft 1.15.2 draws underline and strikethrough with the font's white glyph. */
final class FormulaFontSet extends FormulaFontSetBase {
    FormulaFontSet(FontSet fallback) {
        super(fallback);
    }

    @Override
    public BakedGlyph whiteGlyph() {
        return fallback.whiteGlyph();
    }
}
