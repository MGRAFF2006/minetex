package dev.minetex.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Finds explicit math without treating prices such as $5 as equations. */
public final class MathParser {
    private MathParser() {}

    public static final class Segment {
        private final String text;
        private final String latex;

        public Segment(String text, String latex) {
            this.text = text;
            this.latex = latex;
        }

        public String text() {
            return text;
        }

        public String latex() {
            return latex;
        }

        public boolean isMath() {
            return latex != null;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Segment)) {
                return false;
            }
            Segment segment = (Segment) other;
            return Objects.equals(text, segment.text) && Objects.equals(latex, segment.latex);
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hashCode(text) + Objects.hashCode(latex);
        }

        @Override
        public String toString() {
            return "Segment[text=" + text + ", latex=" + latex + "]";
        }
    }

    public static List<Segment> parse(String text) {
        Objects.requireNonNull(text, "text");
        List<Segment> result = new ArrayList<>();
        int plainStart = 0;
        int cursor = 0;
        while (cursor + 1 < text.length()) {
            String close;
            if (text.startsWith("\\(", cursor) && !isEscaped(text, cursor)) {
                close = "\\)";
            } else if (text.startsWith("$$", cursor) && !isEscaped(text, cursor)) {
                close = "$$";
            } else {
                cursor++;
                continue;
            }

            int end = cursor + 2;
            while (end + 1 < text.length()
                    && (!text.startsWith(close, end) || isEscaped(text, end))) {
                end++;
            }
            if (end + 1 >= text.length()) {
                break;
            }
            String latex = text.substring(cursor + 2, end);
            if (latex.codePoints().allMatch(Character::isWhitespace)) {
                cursor = end + 2;
                continue;
            }
            if (plainStart < cursor) {
                result.add(new Segment(text.substring(plainStart, cursor), null));
            }
            result.add(new Segment(text.substring(cursor, end + 2), latex));
            cursor = end + 2;
            plainStart = cursor;
        }
        if (plainStart < text.length() || result.isEmpty()) {
            result.add(new Segment(text.substring(plainStart), null));
        }
        return Collections.unmodifiableList(result);
    }

    private static boolean isEscaped(String text, int position) {
        int backslashes = 0;
        while (position > 0 && text.charAt(--position) == '\\') {
            backslashes++;
        }
        return backslashes % 2 != 0;
    }
}
