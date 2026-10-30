package dev.minetex.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Minecraft 1.21.5: labelled dynamic textures without glyph texture views. */
final class FormulaTexture {
    private FormulaTexture() {}

    static ResourceLocation createId(long number) {
        return ResourceLocation.fromNamespaceAndPath("minetex", "formula/" + number);
    }

    static BakedGlyph createTextureGlyph(ResourceLocation id, BufferedImage image, float width, float height) {
        NativeImage pixels = new NativeImage(image.getWidth(), image.getHeight(), false);
        for (int py = 0; py < image.getHeight(); py++) {
            for (int px = 0; px < image.getWidth(); px++) {
                pixels.setPixel(px, py, image.getRGB(px, py));
            }
        }
        DynamicTexture texture = new DynamicTexture(() -> id.toString(), pixels);
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return new BakedGlyph(GlyphRenderTypes.createForColorTexture(id),
                0, 1, 0, 1, 0, width, -4, height - 4);
    }
}
