package dev.minetex.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Minecraft 1.20.4: compensate for the earlier native glyph baseline. */
final class FormulaTexture {
    private FormulaTexture() {}

    static ResourceLocation createId(long number) {
        return new ResourceLocation("minetex", "formula/" + number);
    }

    static BakedGlyph createTextureGlyph(ResourceLocation id, BufferedImage image, float width, float height) {
        NativeImage pixels = new NativeImage(image.getWidth(), image.getHeight(), false);
        for (int py = 0; py < image.getHeight(); py++) {
            for (int px = 0; px < image.getWidth(); px++) {
                int argb = image.getRGB(px, py);
                int abgr = (argb & 0xff00ff00) | ((argb >>> 16) & 0xff) | ((argb & 0xff) << 16);
                pixels.setPixelRGBA(px, py, abgr);
            }
        }
        DynamicTexture texture = new DynamicTexture(pixels);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        // This renderer places the same vertical bearings three pixels higher.
        return new BakedGlyph(GlyphRenderTypes.createForColorTexture(id),
                0, 1, 0, 1, 0, width, -1, height - 1);
    }
}
