package dev.minetex.signsmoke;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Observes real world submissions and uploads; it never calls the production layout oracle. */
public final class SignSubmitTrace {
    private static final ArrayDeque<Context> CONTEXTS = new ArrayDeque<>();
    private static final List<Row> ROWS = new ArrayList<>();
    private static final Set<GpuTextureView> INK_TEXTURES = new HashSet<>();

    private SignSubmitTrace() {}

    public static void beginFrame() {
        ROWS.clear();
        CONTEXTS.clear();
    }

    public static void beginSign(SignRenderState state) {
        CONTEXTS.push(new Context(state.blockPos, state.lightCoords, state.drawOutline));
    }

    public static void endSign() {
        CONTEXTS.pop();
    }

    public static void submitted(PoseStack pose, float x, float y, FormattedCharSequence text,
            boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline) {
        if (CONTEXTS.isEmpty()) { return; }
        Context context = CONTEXTS.peek();
        int index = context.nextRow++;
        require(index < 8, "native sign submits at most four rows per face");
        Font font = Minecraft.getInstance().font;
        Font.PreparedText prepared = font.prepareText(text, x, y, color, shadow, true, background);
        List<Glyph> formulas = new ArrayList<>();
        prepared.visit(new Font.GlyphVisitor() {
            @Override public void acceptGlyph(TextRenderable.Styled glyph) {
                if (formula(glyph.style())) {
                    require(INK_TEXTURES.contains(glyph.textureView()), "submitted formula uses an observed nonblank native texture");
                    formulas.add(new Glyph(glyph.left(), glyph.top(), glyph.right(), glyph.bottom()));
                }
            }
        });
        ScreenRectangle bounds = prepared.bounds();
        if (outline != 0) {
            ScreenRectangle outlined = font.prepare8xTextOutline(text, x, y, outline).bounds();
            if (bounds == null) { bounds = outlined; }
            else if (outlined != null) {
                int left = Math.min(bounds.left(), outlined.left());
                int top = Math.min(bounds.top(), outlined.top());
                int right = Math.max(bounds.right(), outlined.right());
                int bottom = Math.max(bounds.bottom(), outlined.bottom());
                bounds = new ScreenRectangle(left, top, right - left, bottom - top);
            }
        }
        ROWS.add(new Row(context.pos, index / 4, index % 4, x, y, text, shadow, mode, light,
                outline, bounds, new Matrix4f(pose.last().pose()), List.copyOf(formulas), color,
                context.nativeLight, context.nativeOutline));
    }

    public static void uploaded(Identifier id, AbstractTexture texture) {
        if (!id.getNamespace().equals("minetex") || !id.getPath().startsWith("sign-texture/")) { return; }
        require(texture instanceof DynamicTexture, "sign upload uses a real DynamicTexture");
        DynamicTexture dynamic = (DynamicTexture) texture;
        requireNativeInk(dynamic.getPixels());
        INK_TEXTURES.add(dynamic.getTextureView());
    }

    public static List<Row> rows(BlockPos pos) {
        return ROWS.stream().filter(row -> row.pos().equals(pos)).toList();
    }

    public static boolean formula(Style style) {
        return style.getFont() instanceof FontDescription.Resource resource
                && resource.id().getNamespace().equals("minetex") && resource.id().getPath().startsWith("sign-font/");
    }

    public static List<Token> tokens(FormattedCharSequence text) {
        List<Token> result = new ArrayList<>();
        text.accept((index, style, codepoint) -> { result.add(new Token(codepoint, style)); return true; });
        return result;
    }

    public static void rejectBlankTexture() {
        boolean rejected = false;
        try (NativeImage blank = new NativeImage(16, 16, true)) {
            try { requireNativeInk(blank); }
            catch (IllegalStateException expected) { rejected = true; }
        }
        require(rejected, "native texture ink assertion rejects a transparent formula rectangle");
    }

    private static void requireNativeInk(NativeImage pixels) {
        int ink = 0;
        int transparent = 0;
        for (int y = 0; y < pixels.getHeight(); y++) {
            for (int x = 0; x < pixels.getWidth(); x++) {
                int alpha = pixels.getPixel(x, y) >>> 24;
                if (alpha >= 32) { ink++; }
                if (alpha == 0) { transparent++; }
            }
        }
        require(ink >= 4 && transparent > 0, "actual sign raster has ink and transparent background; ink=" + ink);
    }

    private static void require(boolean condition, String message) {
        if (!condition) { throw new IllegalStateException("MINETEX_SIGN_SMOKE FAIL: " + message); }
    }

    private static final class Context {
        private final BlockPos pos;
        private final int nativeLight;
        private final boolean nativeOutline;
        private int nextRow;
        private Context(BlockPos pos, int nativeLight, boolean nativeOutline) {
            this.pos = pos;
            this.nativeLight = nativeLight;
            this.nativeOutline = nativeOutline;
        }
    }

    public record Token(int codepoint, Style style) {}
    public record Glyph(float left, float top, float right, float bottom) {}
    public record Row(BlockPos pos, int face, int index, float x, float y, FormattedCharSequence text,
            boolean shadow, Font.DisplayMode mode, int light, int outline, ScreenRectangle bounds,
            Matrix4fc pose, List<Glyph> formulas, int color, int nativeLight, boolean nativeOutline) {}
}
