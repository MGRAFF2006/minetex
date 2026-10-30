package dev.minetex.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MathParserTest {
    @Test
    void separatesBothDelimitersWithoutChangingSurroundingText() {
        assertEquals(List.of(
                new MathParser.Segment("Euler: ", null),
                new MathParser.Segment("\\(e^{i\\pi}+1=0\\)", "e^{i\\pi}+1=0"),
                new MathParser.Segment(" and ", null),
                new MathParser.Segment("$$x^2$$", "x^2"),
                new MathParser.Segment("!", null)),
                MathParser.parse("Euler: \\(e^{i\\pi}+1=0\\) and $$x^2$$!"));
    }

    @Test
    void leavesCurrencyEmptyAndUnclosedMathAsPlainText() {
        for (String text : List.of("$5 and $10", "\\(unfinished", "$$unfinished",
                "\\(  \\)", "$$$$", "", "ordinary text")) {
            assertEquals(List.of(new MathParser.Segment(text, null)), MathParser.parse(text));
        }
    }

    @Test
    void escapedDelimitersAreLiteralAndEscapedClosersDoNotEndMath() {
        assertEquals(List.of(new MathParser.Segment("\\\\(literal\\)", null)),
                MathParser.parse("\\\\(literal\\)"));
        assertEquals(List.of(new MathParser.Segment("\\$$price", null)), MathParser.parse("\\$$price"));
        assertEquals(List.of(new MathParser.Segment("\\(x\\\\)y\\)", "x\\\\)y")),
                MathParser.parse("\\(x\\\\)y\\)"));
    }

    @Test
    void preservesEveryOriginalCharacterForInvalidFormulaFallback() {
        String input = "a $$\\badcommand{x}$$ b \\(\\frac{1}{2}\\) c";
        assertEquals(input, MathParser.parse(input).stream().map(MathParser.Segment::text)
                .reduce("", String::concat));
        assertTrue(MathParser.parse(input).get(1).isMath());
    }
}
