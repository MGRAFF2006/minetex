package dev.minetex.client;

import com.mojang.blaze3d.font.GlyphInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.resources.ResourceLocation;

/** Delegate every ordinary character, including reserved literal PUA, to the native font. */
class FormulaFontSetBase extends FontSet {
    protected final FontSet fallback;

    FormulaFontSetBase(FontSet fallback) {
        super(Minecraft.getInstance().getTextureManager(), new ResourceLocation("minetex", "chat"));
        this.fallback = fallback;
    }

    @Override
    public GlyphInfo getGlyphInfo(char code) {
        FormulaGlyphs.Entry entry = FormulaGlyphs.source(code);
        return entry != null ? entry : fallback.getGlyphInfo(code);
    }

    @Override
    public BakedGlyph getGlyph(char code) {
        FormulaGlyphs.Entry entry = FormulaGlyphs.source(code);
        return entry != null ? entry.glyph() : fallback.getGlyph(code);
    }

    @Override
    public BakedGlyph getRandomGlyph(GlyphInfo info) {
        return info instanceof FormulaGlyphs.Entry
                ? ((FormulaGlyphs.Entry) info).glyph() : fallback.getRandomGlyph(info);
    }
}
