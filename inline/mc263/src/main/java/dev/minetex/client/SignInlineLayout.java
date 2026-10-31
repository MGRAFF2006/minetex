package dev.minetex.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.ActiveArea;
import net.minecraft.client.gui.font.EmptyArea;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.entity.SignText;

/** A complete measured face, or no conversion so the caller can run the original vanilla method. */
public final class SignInlineLayout {
    private final FormattedCharSequence[] rows;
    private final int[] xs;
    private final int[] ys;

    private SignInlineLayout(FormattedCharSequence[] rows, int[] xs, int[] ys) {
        this.rows = rows;
        this.xs = xs;
        this.ys = ys;
    }

    public static Optional<SignInlineLayout> create(Font font, SignText sign, boolean filtered,
            int width, int lineHeight) {
        if (!((width == 90 && lineHeight == 10) || (width == 60 && lineHeight == 9))) {
            return Optional.empty();
        }
        List<Component> source = sign.getMessages(filtered);
        if (source.size() != 4) { return Optional.empty(); }
        FormattedText[] display = new FormattedText[4];
        boolean converted = false;
        for (int i = 0; i < 4; i++) {
            display[i] = FormulaText.renderSign(source.get(i), width);
            converted |= display[i] != source.get(i);
        }
        if (!converted) { return Optional.empty(); }

        FormattedCharSequence[] rows = new FormattedCharSequence[4];
        int[] xs = new int[4];
        int[] tops = new int[4];
        int[] bottoms = new int[4];
        boolean[] empty = new boolean[4];
        for (int i = 0; i < 4; i++) {
            // Selected raw source defines emptiness; spaces and clipped text cannot donate rows.
            empty[i] = source.get(i).getString().isEmpty();
            List<FormattedCharSequence> split = font.split(display[i], width);
            // A refused overwide raw formula must not hide behind first-line truncation beside
            // another converted row. No-conversion faces already returned to vanilla above.
            if (split.size() > 1) { return Optional.empty(); }
            rows[i] = split.isEmpty() ? FormattedCharSequence.EMPTY : split.get(0);
            boolean[] unstable = {false};
            rows[i].accept((index, style, codepoint) -> {
                unstable[0] = style.isObfuscated();
                return !unstable[0];
            });
            if (unstable[0]) { return Optional.empty(); }

            Bounds bounds = new Bounds(font.width(rows[i]));
            font.prepareText(rows[i], 0, 0, -1, false, true, 0).visit(bounds);
            if (sign.hasGlowingText()) {
                // Reserve possible native outline even beyond 16m, avoiding distance-based reflow.
                font.prepare8xTextOutline(rows[i], 0, 0, -1).visit(bounds);
            }
            if (!bounds.isFinite()) { return Optional.empty(); }
            xs[i] = -font.width(rows[i]) / 2; // Preserve native integer advance-based centering.
            if (xs[i] + bounds.left < -width / 2.0f || xs[i] + bounds.right > width / 2.0f) {
                return Optional.empty();
            }
            tops[i] = (int) Math.floor(bounds.top);
            bottoms[i] = (int) Math.ceil(bounds.bottom);
        }
        return SignRowLayout.place(lineHeight, tops, bottoms, empty)
                .map(ys -> new SignInlineLayout(rows, xs, ys));
    }

    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, int color, int outline) {
        for (int i = 0; i < 4; i++) {
            collector.submitText(pose, xs[i], ys[i], rows[i], false, Font.DisplayMode.POLYGON_OFFSET,
                    light, color, 0, outline);
        }
    }

    private static final class Bounds implements Font.GlyphVisitor {
        private float left;
        private float top;
        private float right;
        private float bottom;

        private Bounds(int advance) { right = advance; }

        @Override
        public void acceptGlyph(TextRenderable.Styled glyph) {
            acceptRenderable(glyph);
            includeActive(glyph);
        }

        @Override
        public void acceptRenderable(TextRenderable renderable) {
            include(renderable.left(), renderable.top(), renderable.right(), renderable.bottom());
        }

        @Override
        public void acceptEmptyArea(EmptyArea empty) { includeActive(empty); }

        private void includeActive(ActiveArea area) {
            include(area.activeLeft(), area.activeTop(), area.activeRight(), area.activeBottom());
        }

        private void include(float x0, float y0, float x1, float y1) {
            left = Math.min(left, x0);
            top = Math.min(top, y0);
            right = Math.max(right, x1);
            bottom = Math.max(bottom, y1);
        }

        private boolean isFinite() {
            return Float.isFinite(left) && Float.isFinite(right) && Float.isFinite(top)
                    && Float.isFinite(bottom) && top >= Integer.MIN_VALUE && bottom < Integer.MAX_VALUE;
        }
    }
}
