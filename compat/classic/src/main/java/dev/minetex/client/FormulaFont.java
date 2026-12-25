package dev.minetex.client;

import com.mojang.blaze3d.font.GlyphInfo;
import dev.minetex.core.DisplayRaster;
import java.awt.image.BufferedImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.resources.ResourceLocation;

/** CPU-only formula metrics shared by Minecraft's FontSet API generations. */
final class FormulaFont extends FontSet {
    private final ResourceLocation id;
    private final BufferedImage image;
    private final float width;
    private final float height;
    private final GlyphInfo info;
    private FontSet defaultFont;
    private BakedGlyph baked;
    private int bakedScale;

    static ResourceLocation createId(long number) {
        return FormulaTexture.createId(number);
    }

    FormulaFont(ResourceLocation id, BufferedImage image) {
        super(Minecraft.getInstance().getTextureManager(), id);
        this.id = id;
        this.image = image;
        float scale = Math.min(16.0f / image.getHeight(), 200.0f / image.getWidth());
        width = image.getWidth() * scale;
        height = image.getHeight() * scale;
        info = FormulaGlyphInfo.create(width + 1, () -> getGlyph(0));
    }

    void setDefaultFont(FontSet font) {
        defaultFont = font;
    }

    // FontSet only exposes this getter from 1.20.5 onward.
    public ResourceLocation name() {
        return id;
    }

    // Both signatures are needed across FontSet API generations.
    public GlyphInfo getGlyphInfo(int codepoint, boolean filterFishyGlyphs) {
        return info;
    }

    public GlyphInfo getGlyphInfo(int codepoint) {
        return info;
    }

    @Override
    public BakedGlyph getGlyph(int codepoint) {
        int guiScale = (int) Math.ceil(Minecraft.getInstance().getWindow().getGuiScale());
        if (bakedScale != guiScale) {
            close();
        }
        if (baked == null) {
            BufferedImage fitted = DisplayRaster.fit(image, width, height, guiScale);
            baked = FormulaTexture.createTextureGlyph(id, fitted, width, height);
            bakedScale = guiScale;
        }
        return baked;
    }

    @Override
    public BakedGlyph getRandomGlyph(GlyphInfo glyphInfo) {
        return getGlyph(0);
    }

    @Override
    public BakedGlyph whiteGlyph() {
        return defaultFont.whiteGlyph();
    }

    @Override
    public void close() {
        if (baked != null) {
            Minecraft.getInstance().getTextureManager().release(id);
            baked = null;
        }
    }
}
