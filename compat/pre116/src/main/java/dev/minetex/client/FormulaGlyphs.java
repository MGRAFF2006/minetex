package dev.minetex.client;

import com.mojang.blaze3d.font.GlyphInfo;
import dev.minetex.client.mixin.FontMixin;
import dev.minetex.core.FormulaRenderer;
import java.awt.image.BufferedImage;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Formula glyphs exist only in the private font returned to ChatComponent. */
public final class FormulaGlyphs {
    private static final int FIRST_PRIVATE = 0xe000;
    private static final int PRIVATE_COUNT = 0xf900 - FIRST_PRIVATE;
    private static final int MAX_FORMULAS = 256;
    private static final long MAX_BYTES = 16L * 1024 * 1024;
    private static final FormulaRenderer RENDERER = new FormulaRenderer();
    private static final BitSet RESERVED = new BitSet(PRIVATE_COUNT);
    private static final Map<String, Entry> BY_SOURCE = new HashMap<>();
    private static final Map<Character, Entry> BY_CODE = new HashMap<>();
    private static long bytes;
    private static long nextId;
    private static boolean reloadPending;
    private static Font originalFont;
    private static FontSet originalSet;
    private static Font chatFont;

    private FormulaGlyphs() {}

    /** Reserve literal characters before parsing or allocating any formula in this message. */
    public static synchronized boolean reserve(Component original) {
        boolean collision = false;
        String text = original.getString();
        for (int index = 0; index < text.length(); index++) {
            char value = text.charAt(index);
            if (value >= FIRST_PRIVATE && value < FIRST_PRIVATE + PRIVATE_COUNT) {
                RESERVED.set(value - FIRST_PRIVATE);
                collision |= BY_CODE.containsKey(value);
            }
        }
        if (collision) {
            discardMappings();
        }
        return collision;
    }

    public static synchronized Optional<Character> register(String source) {
        Entry cached = BY_SOURCE.get(source);
        if (cached != null) {
            return Optional.of(cached.code);
        }
        if (BY_SOURCE.size() >= MAX_FORMULAS) {
            return Optional.empty();
        }
        int slot = RESERVED.nextClearBit(0);
        while (slot < PRIVATE_COUNT && BY_CODE.containsKey((char) (FIRST_PRIVATE + slot))) {
            slot = RESERVED.nextClearBit(slot + 1);
        }
        if (slot >= PRIVATE_COUNT) {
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
        char code = (char) (FIRST_PRIVATE + slot);
        Entry entry = new Entry(code, new ResourceLocation("minetex", "formula/" + nextId++), image);
        BY_SOURCE.put(source, entry);
        BY_CODE.put(code, entry);
        bytes += imageBytes;
        return Optional.of(code);
    }

    static synchronized Entry source(char code) {
        return BY_CODE.get(code);
    }

    public static synchronized Font font(Font original) {
        FontSet fallback = ((FontMixin) (Object) original).minetex$getFontSet();
        if (originalFont != original || originalSet != fallback) {
            originalFont = original;
            originalSet = fallback;
            chatFont = new Font(Minecraft.getInstance().getTextureManager(), new FormulaFontSet(fallback));
        }
        chatFont.setBidirectional(original.isBidirectional());
        return chatFont;
    }

    public static synchronized boolean hasFormulas() {
        return !BY_SOURCE.isEmpty();
    }

    /** Atlas reloads replace native glyphs; formula code points must stay valid until reflow. */
    public static synchronized void reload() {
        for (Entry entry : BY_SOURCE.values()) {
            entry.release();
        }
        originalFont = null;
        originalSet = null;
        chatFont = null;
        reloadPending = true;
    }

    public static synchronized boolean takeReload() {
        boolean result = reloadPending;
        reloadPending = false;
        return result;
    }

    /** Vanilla has already removed raw messages and display lines when this is called. */
    public static synchronized void clear() {
        discardMappings();
        RESERVED.clear();
        RENDERER.clear();
        reloadPending = false;
    }

    private static void discardMappings() {
        for (Entry entry : BY_SOURCE.values()) {
            entry.release();
        }
        BY_SOURCE.clear();
        BY_CODE.clear();
        bytes = 0;
    }

    static final class Entry implements GlyphInfo {
        private final char code;
        private final ResourceLocation id;
        private final BufferedImage image;
        private final float width;
        private final float height;
        private BakedGlyph baked;

        private Entry(char code, ResourceLocation id, BufferedImage image) {
            this.code = code;
            this.id = id;
            this.image = image;
            float scale = Math.min(16.0f / image.getHeight(), 200.0f / image.getWidth());
            width = image.getWidth() * scale;
            height = image.getHeight() * scale;
        }

        @Override
        public float getAdvance() {
            return width + 1;
        }

        BakedGlyph glyph() {
            if (baked == null) {
                baked = FormulaTexture.createTextureGlyph(id, image, width, height);
            }
            return baked;
        }

        private void release() {
            if (baked != null) {
                Minecraft.getInstance().getTextureManager().release(id);
                baked = null;
            }
        }
    }
}
