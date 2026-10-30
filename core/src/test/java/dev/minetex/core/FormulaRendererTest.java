package dev.minetex.core;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

class FormulaRendererTest {
    @Test
    void rendersRealMathToTransparentPixelsWithUsefulMetrics() {
        FormulaRenderer renderer = new FormulaRenderer();
        for (String source : List.of("e^{i\\pi}+1=0", "\\frac{1}{\\sqrt{2}}",
                "\\sum_{n=1}^{\\infty}\\frac{1}{n^2}=\\frac{\\pi^2}{6}",
                "\\begin{pmatrix}a&b\\\\c&d\\end{pmatrix}")) {
            var result = renderer.render(source).orElseThrow();
            BufferedImage image = result.image();
            assertTrue(result.baseline() > 0 && result.baseline() <= image.getHeight());
            assertTrue(image.getWidth() <= FormulaRenderer.MAX_WIDTH);
            assertTrue(image.getHeight() <= FormulaRenderer.MAX_HEIGHT);
            boolean transparent = false;
            boolean painted = false;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int alpha = image.getRGB(x, y) >>> 24;
                    transparent |= alpha == 0;
                    painted |= alpha != 0;
                }
            }
            assertTrue(transparent, source);
            assertTrue(painted, source);
        }
    }

    @Test
    void invalidOrExecutableTexFallsBackWithoutRendering() {
        FormulaRenderer renderer = new FormulaRenderer();
        for (String source : List.of("", "\\frac{", "\\notacommand{x}",
                "\\def\\x{\\x}\\x", "\\newcommand{\\x}{x}", "\\includegraphics{/etc/passwd}",
                "\\rule{999999999pt}{999999999pt}", "\\hspace{999999999pt}",
                "\\begin{array}{*{99999999}{c}}x\\end{array}")) {
            assertTrue(renderer.render(source).isEmpty(), source);
        }
    }

    @Test
    void rejectsOversizedSourceDeepNestingAndOversizedOutput() {
        FormulaRenderer renderer = new FormulaRenderer();
        assertTrue(renderer.render("x".repeat(FormulaRenderer.MAX_SOURCE_LENGTH + 1)).isEmpty());
        assertTrue(renderer.render("{".repeat(17) + "x" + "}".repeat(17)).isEmpty());
        assertTrue(renderer.render("W".repeat(100)).isEmpty());
        assertTrue(renderer.render("\\alpha ".repeat(65)).isEmpty());
    }

    @Test
    void repeatedMathReusesRasterAndOldEntriesAreEvicted() {
        FormulaRenderer renderer = new FormulaRenderer();
        var first = renderer.render("x_0").orElseThrow();
        assertSame(first, renderer.render("x_0").orElseThrow());
        for (int index = 1; index <= FormulaRenderer.MAX_CACHE_ENTRIES; index++) {
            assertTrue(renderer.render("x_{" + index + "}").isPresent());
        }
        assertNotSame(first, renderer.render("x_0").orElseThrow());
        var beforeClear = renderer.render("y").orElseThrow();
        renderer.clear();
        assertNotSame(beforeClear, renderer.render("y").orElseThrow());
    }
}
