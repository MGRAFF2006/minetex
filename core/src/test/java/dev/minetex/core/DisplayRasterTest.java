package dev.minetex.core;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

class DisplayRasterTest {
    @Test
    void everyThinRuleSurvivesWhereUnfilteredSamplingLosesSome() {
        int lostWithoutFiltering = 0;
        for (int rule = 0; rule < 63; rule++) {
            BufferedImage image = new BufferedImage(40, 63, BufferedImage.TYPE_INT_ARGB);
            for (int x = 0; x < 40; x++) { image.setRGB(x, rule, 0xffffffff); }
            BufferedImage fitted = DisplayRaster.fit(image, 10, 16, 2);
            assertEquals(20, fitted.getWidth());
            assertEquals(32, fitted.getHeight());
            int strongest = 0;
            boolean sampled = false;
            for (int y = 0; y < 32; y++) {
                strongest = Math.max(strongest, fitted.getRGB(10, y) >>> 24);
                sampled |= image.getRGB(10, (int) ((y + 0.5) * 63 / 32)) != 0;
            }
            assertTrue(strongest >= 60, "rule " + rule + " has alpha " + strongest);
            if (!sampled) { lostWithoutFiltering++; }
        }
        assertEquals(31, lostWithoutFiltering);
    }

    @Test
    void formulaInkIsKeptAtEveryGuiAndChatScale() {
        String source = "\\sum_{n=1}^{\\infty}\\frac{1}{n^2}=\\frac{\\pi^2}{6}";
        BufferedImage image = new FormulaRenderer().render(source).orElseThrow().image();
        double ink = ink(image);
        for (float scale : List.of(0.5f, 1f, 1.3f, 2f, 3f, 4f)) {
            float width = image.getWidth() * 16.0f / image.getHeight();
            BufferedImage fitted = DisplayRaster.fit(image, width, 16, scale);
            assertTrue(fitted.getHeight() <= 16 * scale);
            assertEquals(ink, ink(fitted), 0.01, "scale " + scale);
        }
    }

    @Test
    void keepsColourAndNeverEnlarges() {
        BufferedImage image = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 4; x += 2) {
            for (int y = 0; y < 2; y++) { image.setRGB(x, y, 0xff3366cc); }
        }
        BufferedImage fitted = DisplayRaster.fit(image, 2, 1, 1);
        assertEquals(0x803366cc, fitted.getRGB(0, 0));
        assertEquals(0x803366cc, fitted.getRGB(1, 0));
        assertSame(image, DisplayRaster.fit(image, 4, 2, 3));
    }

    /** Mean opacity, which averaging preserves and dropped rows would not. */
    private static double ink(BufferedImage image) {
        double sum = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) { sum += (image.getRGB(x, y) >>> 24) / 255.0; }
        }
        return sum / image.getWidth() / image.getHeight();
    }
}
