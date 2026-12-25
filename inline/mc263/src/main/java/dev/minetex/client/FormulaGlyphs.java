package dev.minetex.client;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.minetex.core.DisplayRaster;
import dev.minetex.core.FormulaRenderer;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

/** Separate bounded surface lifetimes using one glyph and GPU implementation. */
public final class FormulaGlyphs {
    private static final Registry CHAT = new Registry("formula/", 256, 16L * 1024 * 1024, null);
    private static final Registry BOOK = new Registry("book-formula/", 64, 8L * 1024 * 1024, "book-texture/");
    private static final Registry SIGN = new Registry("sign-font/", 128, 8L * 1024 * 1024, "sign-texture/");
    private static final List<Entry> RETIRED_BOOKS = new ArrayList<>();
    private static final List<Entry> RETIRED_SIGNS = new ArrayList<>();
    private static final Map<FontDescription, Entry> RETIRED_SIGN_FONTS = new HashMap<>();
    private static final SignFrameState SIGN_FRAMES = new SignFrameState();
    private static long retiredBookBytes;
    private static long retiredSignBytes;
    private static long nextId;

    private FormulaGlyphs() {}

    public static synchronized Optional<FontDescription> register(String source) {
        return CHAT.register(source, Integer.MAX_VALUE, 0, 0);
    }

    public static synchronized Optional<FontDescription> registerBook(String source) {
        return registerBook(source, 114);
    }

    public static synchronized Optional<FontDescription> registerBook(String source, int maxWidth) {
        return BOOK.register(source, maxWidth, RETIRED_BOOKS.size(), retiredBookBytes);
    }

    public static synchronized Optional<FontDescription> registerSign(String source, int maxWidth) {
        if (!SIGN_FRAMES.mayAdmit()) {
            return Optional.empty();
        }
        return SIGN.register(source, maxWidth, RETIRED_SIGNS.size(), retiredSignBytes);
    }

    public static synchronized GlyphSource source(FontDescription font) {
        Entry entry = CHAT.byFont.get(font);
        if (entry == null) { entry = BOOK.byFont.get(font); }
        if (entry == null) { entry = SIGN.byFont.get(font); }
        return entry != null ? entry : RETIRED_SIGN_FONTS.get(font);
    }

    public static synchronized boolean hasFormulas() {
        return !CHAT.bySource.isEmpty();
    }

    /** Called after vanilla clears all display lines, so no live chat glyph is invalidated. */
    public static synchronized void clear() {
        CHAT.bySource.values().forEach(Entry::release);
        CHAT.reset();
    }

    /** Retire after extraction; the completed frame may still refer to these texture views. */
    public static synchronized void clearBooks() {
        RETIRED_BOOKS.addAll(BOOK.bySource.values());
        retiredBookBytes += BOOK.bytes;
        BOOK.reset();
    }

    /** Called on the render thread after a frame, or before the texture manager shuts down. */
    public static synchronized void releaseRetiredBooks() {
        RenderSystem.assertOnRenderThread();
        RETIRED_BOOKS.forEach(Entry::release);
        RETIRED_BOOKS.clear();
        retiredBookBytes = 0;
    }

    public static synchronized int bookCount() {
        return BOOK.bySource.size();
    }

    public static synchronized long bookBytes() {
        return BOOK.bytes;
    }

    public static synchronized int retiredBookCount() {
        return RETIRED_BOOKS.size();
    }

    public static SignFrameState signFrames() {
        return SIGN_FRAMES;
    }

    /** Called only after the native client has successfully installed a non-null world. */
    public static synchronized void beginSigns() {
        SIGN_FRAMES.beginSession();
    }

    /** Stop admission before teardown can pump tasks or render nested loading/title frames. */
    public static synchronized void retireSigns() {
        SIGN_FRAMES.retireSession(!SIGN.bySource.isEmpty() || !RETIRED_SIGNS.isEmpty());
        RETIRED_SIGNS.addAll(SIGN.bySource.values());
        RETIRED_SIGN_FONTS.putAll(SIGN.byFont);
        retiredSignBytes += SIGN.bytes;
        SIGN.reset();
    }

    /** Unlike books, retired sign fonts remain resolvable until late world preparation drains. */
    public static synchronized void releaseRetiredSigns() {
        RenderSystem.assertOnRenderThread();
        if (SIGN_FRAMES.isPoisoned()) { return; }
        RETIRED_SIGNS.forEach(Entry::release);
        RETIRED_SIGNS.clear();
        RETIRED_SIGN_FONTS.clear();
        retiredSignBytes = 0;
        SIGN_FRAMES.retirementDrained();
    }

    /** Both world renderers have closed; even failed submissions can no longer use these views. */
    public static synchronized void shutdownSigns() {
        RenderSystem.assertOnRenderThread();
        SIGN_FRAMES.shutdown();
        retireSigns();
        RETIRED_SIGNS.forEach(Entry::release);
        RETIRED_SIGNS.clear();
        RETIRED_SIGN_FONTS.clear();
        retiredSignBytes = 0;
        SIGN_FRAMES.retirementDrained();
    }

    public static synchronized int signCount() {
        return SIGN.bySource.size();
    }

    public static synchronized int retiredSignCount() {
        return RETIRED_SIGNS.size();
    }

    public static synchronized long signBytes() {
        return SIGN.bytes + retiredSignBytes;
    }

    private static final class Registry {
        private final String prefix;
        private final int maxEntries;
        private final long maxBytes;
        private final ArrayDeque<Identifier> textureSlots;
        private final FormulaRenderer renderer = new FormulaRenderer();
        private final Map<String, Entry> bySource = new HashMap<>();
        private final Map<FontDescription, Entry> byFont = new HashMap<>();
        private long bytes;

        private Registry(String prefix, int maxEntries, long maxBytes, String texturePrefix) {
            this.prefix = prefix;
            this.maxEntries = maxEntries;
            this.maxBytes = maxBytes;
            textureSlots = texturePrefix == null ? null : new ArrayDeque<>();
            if (textureSlots != null) {
                // Vanilla memoizes render types by texture ID for the lifetime of the JVM.
                // Fonts stay fresh; only drained texture slots may be reused.
                for (int i = 0; i < maxEntries; i++) {
                    textureSlots.add(Identifier.fromNamespaceAndPath("minetex", texturePrefix + i));
                }
            }
        }

        private Optional<FontDescription> register(String source, int maxWidth, int retiredCount, long retiredBytes) {
            Entry cached = bySource.get(source);
            if (cached != null) {
                return cached.info.getAdvance(false) <= maxWidth ? Optional.of(cached.font) : Optional.empty();
            }
            // Refuse exhausted sessions before parsing/rasterization. The renderer also bounds
            // source length, dimensions and its own cache before a native/GPU allocation occurs.
            if (bySource.size() + retiredCount >= maxEntries || bytes + retiredBytes >= maxBytes) {
                return Optional.empty();
            }
            var rendered = renderer.render(source);
            if (rendered.isEmpty()) {
                return Optional.empty();
            }
            BufferedImage image = rendered.get().image();
            long imageBytes = 4L * image.getWidth() * image.getHeight();
            if (bytes + retiredBytes + imageBytes > maxBytes) {
                return Optional.empty();
            }
            float scale = Math.min(16.0f / image.getHeight(), 200.0f / image.getWidth());
            if (image.getWidth() * scale + 1 > maxWidth) {
                return Optional.empty();
            }
            Identifier id = Identifier.fromNamespaceAndPath("minetex", prefix + nextId++);
            Identifier textureId = textureSlots == null ? id : textureSlots.removeFirst();
            Entry entry = new Entry(new FontDescription.Resource(id), textureId, image, textureSlots);
            bySource.put(source, entry);
            byFont.put(entry.font, entry);
            bytes += imageBytes;
            return Optional.of(entry.font);
        }

        private void reset() {
            bySource.clear();
            byFont.clear();
            bytes = 0;
            renderer.clear();
        }
    }

    private static final class Entry implements GlyphSource, BakedGlyph {
        private final FontDescription font;
        private final Identifier id;
        private final ArrayDeque<Identifier> textureSlots;
        private final BufferedImage image;
        private final float width;
        private final float height;
        private final GlyphInfo info;
        private GameTexture texture;
        private BakedSheetGlyph baked;
        private float bakedScale;
        private boolean released;

        private Entry(FontDescription font, Identifier id, BufferedImage image, ArrayDeque<Identifier> textureSlots) {
            this.font = font;
            this.id = id;
            this.image = image;
            this.textureSlots = textureSlots;
            float scale = Math.min(16.0f / image.getHeight(), 200.0f / image.getWidth());
            width = image.getWidth() * scale;
            height = image.getHeight() * scale;
            info = GlyphInfo.simple(width + 1);
        }

        private void release() {
            if (textureSlots != null && released) {
                return;
            }
            if (baked != null) {
                texture.close();
                texture = null;
                baked = null;
            }
            if (textureSlots != null) {
                // Even an unbaked entry reserved a slot. Return it only at frame retirement.
                released = true;
                textureSlots.addLast(id);
            }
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
        public TextRenderable.Styled createGlyph(float x, float y, int color, int shadowColor,
                Style style, float boldOffset, float shadowOffset) {
            if (textureSlots != null && released) {
                throw new IllegalStateException("Book glyph used after completed-frame retirement");
            }
            // World signs have no fixed screen size, so they keep the full raster.
            float pixelScale = 0;
            if (textureSlots != SIGN.textureSlots) {
                pixelScale = (float) Math.ceil(Minecraft.getInstance().getWindow().getGuiScale());
                if (textureSlots == CHAT.textureSlots) {
                    pixelScale *= Minecraft.getInstance().options.chatScale().get().floatValue();
                }
            }
            if (baked != null && bakedScale != pixelScale) {
                texture.close();
                texture = null;
                baked = null;
            }
            if (baked == null) {
                BufferedImage fitted = pixelScale == 0 ? image : DisplayRaster.fit(image, width, height, pixelScale);
                NativeImage pixels = new NativeImage(fitted.getWidth(), fitted.getHeight(), false);
                for (int py = 0; py < fitted.getHeight(); py++) {
                    for (int px = 0; px < fitted.getWidth(); px++) {
                        pixels.setPixel(px, py, fitted.getRGB(px, py));
                    }
                }
                texture = new GameTexture(id, pixels);
                baked = new BakedSheetGlyph(info, GlyphRenderTypes.createForColorTexture(id),
                        texture.view(), 0, 1, 0, 1, 0, width, -4, height - 4);
                bakedScale = pixelScale;
            }
            return baked.createGlyph(x, y, color, shadowColor, style, 0, shadowOffset);
        }
    }
}
