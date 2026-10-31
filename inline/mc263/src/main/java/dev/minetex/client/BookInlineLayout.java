package dev.minetex.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.ActiveArea;
import net.minecraft.client.gui.font.EmptyArea;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/** A display-only book page whose visible and interactive bounds fit the vanilla page. */
public final class BookInlineLayout {
    private static final int WIDTH = 114;
    private static final int HEIGHT = 128;
    private final List<Row> rows;

    private BookInlineLayout(List<Row> rows) {
        this.rows = List.copyOf(rows);
    }

    /** Empty means vanilla must render the original page, including its original wrapping. */
    public static Optional<BookInlineLayout> create(Font font, FormattedText original) {
        FormattedText display = FormulaText.renderBook(original, WIDTH);
        if (display == original) {
            return Optional.empty();
        }

        List<Row> rows = new ArrayList<>();
        int nextTop = 0;
        for (FormattedCharSequence line : font.split(display, WIDTH)) {
            Bounds bounds = new Bounds(font.width(line), font.lineHeight);
            font.prepareText(line, 0, 0, -1, false, true, 0).visit(bounds);
            if (!bounds.isFinite()) {
                return Optional.empty();
            }
            int left = (int) Math.floor(bounds.left);
            int top = (int) Math.floor(bounds.top);
            int right = (int) Math.ceil(bounds.right);
            int bottom = (int) Math.ceil(bounds.bottom);
            long rowWidth = (long) right - left;
            long rowHeight = (long) bottom - top;
            if (rowWidth > WIDTH || rowHeight > HEIGHT - nextTop) {
                return Optional.empty();
            }
            rows.add(new Row(line, -left, nextTop - top));
            nextTop += (int) rowHeight;
        }
        return Optional.of(new BookInlineLayout(rows));
    }

    /** Both painting and vanilla style lookup visit the same positioned lines. */
    public void visit(ActiveTextCollector collector, int left, int top) {
        for (Row row : rows) {
            collector.accept(left + row.x(), top + row.y(), row.text());
        }
    }

    private record Row(FormattedCharSequence text, int x, int y) {}

    private static final class Bounds implements Font.GlyphVisitor {
        private float left;
        private float top;
        private float right;
        private float bottom;

        private Bounds(int advance, int lineHeight) {
            right = advance;
            bottom = lineHeight;
        }

        @Override
        public void acceptGlyph(TextRenderable.Styled glyph) {
            acceptRenderable(glyph);
            acceptActiveArea(glyph);
        }

        @Override
        public void acceptRenderable(TextRenderable renderable) {
            include(renderable.left(), renderable.top(), renderable.right(), renderable.bottom());
        }

        @Override
        public void acceptEmptyArea(EmptyArea empty) {
            acceptActiveArea(empty);
        }

        private void acceptActiveArea(ActiveArea area) {
            include(area.activeLeft(), area.activeTop(), area.activeRight(), area.activeBottom());
        }

        private void include(float x0, float y0, float x1, float y1) {
            left = Math.min(left, x0);
            top = Math.min(top, y0);
            right = Math.max(right, x1);
            bottom = Math.max(bottom, y1);
        }

        private boolean isFinite() {
            return Float.isFinite(left) && Float.isFinite(top)
                    && Float.isFinite(right) && Float.isFinite(bottom);
        }
    }
}
