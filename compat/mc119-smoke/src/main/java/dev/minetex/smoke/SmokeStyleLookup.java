package dev.minetex.smoke;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** Query the real focused chat hit test at the center of its actual equation vertices. */
public final class SmokeStyleLookup {
    private static boolean reported;
    private static boolean observedThisFrame;

    private SmokeStyleLookup() {}

    public static void beginFrame() {
        observedThisFrame = false;
    }

    public static void endFrame(Minecraft minecraft) {
        if (dev.minetex.client.FormulaGlyphs.hasFormulas()
                && minecraft.options.chatWidth().get() == 1.0 && !observedThisFrame) {
            throw new IllegalStateException("MINETEX_SMOKE FAIL: full-width focused chat did not exercise styled-formula hit testing");
        }
    }

    public static void check(Font font, FormattedCharSequence text, int x, int y,
            int color, PoseStack pose) {
        Style[] selected = {null};
        int[] prefixLength = {0};
        text.accept((index, style, codepoint) -> {
            if (SmokeFont.isFormula(style) && style.getClickEvent() != null && style.getHoverEvent() != null) {
                selected[0] = style;
                return false;
            }
            prefixLength[0]++;
            return true;
        });
        if (selected[0] == null) {
            return;
        }
        Style expected = selected[0];
        FormattedCharSequence prefix = sink -> {
            int[] visited = {0};
            return text.accept((index, style, codepoint) ->
                    visited[0]++ < prefixLength[0] && sink.accept(index, style, codepoint));
        };
        int prefixWidth = font.width(prefix);
        FormattedCharSequence equation = sink -> sink.accept(0, expected, 0xfffc);
        SmokeBounds bounds = SmokeGeometry.bounds(font, equation, x + prefixWidth, y, color, true);
        Vector4f point = new Vector4f(bounds.x() + bounds.width() / 2.0f,
                (bounds.top() + bounds.bottom()) / 2.0f, 0, 1);
        point.transform(pose.last().pose());
        if (!Float.isFinite(point.w()) || point.w() == 0
                || !Float.isFinite(point.x() / point.w()) || !Float.isFinite(point.y() / point.w())) {
            throw new IllegalStateException("Nonfinite native formula hit-test coordinates");
        }
        Style actual = Minecraft.getInstance().gui.getChat()
                .getClickedComponentStyleAt(point.x() / point.w(), point.y() / point.w());
        if (actual == null || !expected.getFont().equals(actual.getFont())
                || !expected.getColor().equals(actual.getColor())
                || !expected.getClickEvent().equals(actual.getClickEvent())
                || !expected.getHoverEvent().equals(actual.getHoverEvent())) {
            throw new IllegalStateException("MINETEX_SMOKE FAIL: actual chat hit test lost displayed formula metadata at "
                    + point.x() / point.w() + "," + point.y() / point.w() + ": " + actual);
        }
        observedThisFrame = true;
        if (!reported) {
            System.out.println("MINETEX_SMOKE actual focused-chat formula hit test preserves font/color/click/hover metadata");
            reported = true;
        }
    }
}
