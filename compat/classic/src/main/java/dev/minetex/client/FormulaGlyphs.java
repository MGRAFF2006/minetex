package dev.minetex.client;

import dev.minetex.core.FormulaRenderer;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;

/** A bounded chat-session registry. Font metrics do not upload GPU textures. */
public final class FormulaGlyphs {
    private static final int MAX_FORMULAS = 256;
    private static final long MAX_BYTES = 16L * 1024 * 1024;
    private static final FormulaRenderer RENDERER = new FormulaRenderer();
    private static final Map<String, FormulaFont> BY_SOURCE = new HashMap<>();
    private static final Map<ResourceLocation, FormulaFont> BY_FONT = new HashMap<>();
    private static long bytes;
    private static long nextId;

    private FormulaGlyphs() {}

    public static synchronized Optional<ResourceLocation> register(String source) {
        FormulaFont cached = BY_SOURCE.get(source);
        if (cached != null) {
            return Optional.of(cached.name());
        }
        if (BY_SOURCE.size() >= MAX_FORMULAS) {
            return Optional.empty();
        }
        Optional<FormulaRenderer.RenderedFormula> rendered = RENDERER.render(source);
        if (!rendered.isPresent()) {
            return Optional.empty();
        }
        BufferedImage image = rendered.get().image();
        long imageBytes = 4L * image.getWidth() * image.getHeight();
        if (bytes + imageBytes > MAX_BYTES) {
            return Optional.empty();
        }
        ResourceLocation id = FormulaFont.createId(nextId++);
        FormulaFont font = new FormulaFont(id, image);
        BY_SOURCE.put(source, font);
        BY_FONT.put(id, font);
        bytes += imageBytes;
        return Optional.of(id);
    }

    public static synchronized FontSet source(ResourceLocation font) {
        return BY_FONT.get(font);
    }

    /** Use vanilla's white glyph for inherited underline and strikethrough effects. */
    public static synchronized FontSet source(ResourceLocation font, FontSet defaultFont) {
        FormulaFont result = BY_FONT.get(font);
        if (result != null) {
            result.setDefaultFont(defaultFont);
        }
        return result;
    }

    public static synchronized boolean hasFormulas() {
        return !BY_SOURCE.isEmpty();
    }

    /** Called after vanilla clears all display lines, so no live glyph is invalidated. */
    public static synchronized void clear() {
        for (FormulaFont font : BY_SOURCE.values()) {
            font.close();
        }
        BY_SOURCE.clear();
        BY_FONT.clear();
        bytes = 0;
        RENDERER.clear();
    }
}
