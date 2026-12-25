package dev.minetex.client;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.platform.NativeImage;
import dev.minetex.core.DisplayRaster;
import dev.minetex.core.FormulaRenderer;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** A bounded chat-session font registry. GPU upload happens only when drawing. */
public final class FormulaGlyphs {
    private static final int MAX_FORMULAS = 256;
    private static final long MAX_BYTES = 16L * 1024 * 1024;
    private static final FormulaRenderer RENDERER = new FormulaRenderer();
    private static final Map<String, Entry> BY_SOURCE = new HashMap<>();
    private static final Map<FontDescription, Entry> BY_FONT = new HashMap<>();
    private static long bytes;
    private static long nextId;

    private FormulaGlyphs() {}

    public static synchronized Optional<FontDescription> register(String source) {
        Entry cached = BY_SOURCE.get(source);
        if (cached != null) {
            return Optional.of(cached.font);
        }
        if (BY_SOURCE.size() >= MAX_FORMULAS) {
            return Optional.empty();
        }
        var rendered = RENDERER.render(source);
        if (rendered.isEmpty()) {
            return Optional.empty();
        }
        BufferedImage image = rendered.get().image();
        long imageBytes = 4L * image.getWidth() * image.getHeight();
        if (bytes + imageBytes > MAX_BYTES) {
            return Optional.empty();
        }
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("minetex", "formula/" + nextId++);
        Entry entry = new Entry(new FontDescription.Resource(id), id, image);
        BY_SOURCE.put(source, entry);
        BY_FONT.put(entry.font, entry);
        bytes += imageBytes;
        return Optional.of(entry.font);
    }

    public static synchronized GlyphSource source(FontDescription font) {
        return BY_FONT.get(font);
    }

    public static synchronized boolean hasFormulas() {
        return !BY_SOURCE.isEmpty();
    }

    /** Called after vanilla clears all display lines, so no live chat glyph is invalidated. */
    public static synchronized void clear() {
        for (Entry entry : BY_SOURCE.values()) {
            if (entry.baked != null) {
                Minecraft.getInstance().getTextureManager().release(entry.id);
            }
        }
        BY_SOURCE.clear();
        BY_FONT.clear();
        bytes = 0;
        RENDERER.clear();
    }

    private static final class Entry implements GlyphSource, BakedGlyph {
        private final FontDescription font;
        private final ResourceLocation id;
        private final BufferedImage image;
        private final float width;
        private final float height;
        private final GlyphInfo info;
        private BakedSheetGlyph baked;
        private float bakedScale;

        private Entry(FontDescription font, ResourceLocation id, BufferedImage image) {
            this.font = font;
            this.id = id;
            this.image = image;
            float scale = Math.min(16.0f / image.getHeight(), 200.0f / image.getWidth());
            width = image.getWidth() * scale;
            height = image.getHeight() * scale;
            info = GlyphInfo.simple(width + 1);
        }

        @Override
        public BakedGlyph getGlyph(int codepoint) {
            return this;
        }

        @Override
        public BakedGlyph getRandomGlyph(RandomSource random, int width) {
            return this;
        }

        @Override
        public GlyphInfo info() {
            return info;
        }

        @Override
        public TextRenderable createGlyph(float x, float y, int color, int shadowColor,
                Style style, float boldOffset, float shadowOffset) {
            // Chat text is drawn at the GUI scale times the player's chat scale.
            float pixelScale = (float) (Math.ceil(Minecraft.getInstance().getWindow().getGuiScale())
                    * Minecraft.getInstance().options.chatScale().get());
            if (baked != null && bakedScale != pixelScale) {
                Minecraft.getInstance().getTextureManager().release(id);
                baked = null;
            }
            if (baked == null) {
                BufferedImage fitted = DisplayRaster.fit(image, width, height, pixelScale);
                NativeImage pixels = new NativeImage(fitted.getWidth(), fitted.getHeight(), false);
                for (int py = 0; py < fitted.getHeight(); py++) {
                    for (int px = 0; px < fitted.getWidth(); px++) {
                        pixels.setPixel(px, py, fitted.getRGB(px, py));
                    }
                }
                DynamicTexture texture = new DynamicTexture(() -> id.toString(), pixels);
                Minecraft.getInstance().getTextureManager().register(id, texture);
                baked = new BakedSheetGlyph(info, GlyphRenderTypes.createForColorTexture(id),
                        texture.getTextureView(), 0, 1, 0, 1, 0, width, -4, height - 4);
                bakedScale = pixelScale;
            }
            return baked.createGlyph(x, y, color, shadowColor, style, 0, shadowOffset);
        }
    }
}
