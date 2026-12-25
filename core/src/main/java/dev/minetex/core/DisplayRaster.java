package dev.minetex.core;

import java.awt.image.BufferedImage;

/** Matches rasters to screen pixels, since Minecraft's GUI textures are sampled without filtering. */
public final class DisplayRaster {
    private DisplayRaster() {}

    /** Shrinks to the screen pixels covered by a GUI-unit size; never enlarges. */
    public static BufferedImage fit(BufferedImage image, float width, float height, float pixelScale) {
        // Rounding down repeats an occasional pixel. Rounding up would skip one, and a stroke with it.
        return shrink(image, (int) (width * pixelScale + 0.001f), (int) (height * pixelScale + 0.001f));
    }

    /** Averages every source pixel into the result, so thin strokes fade instead of vanishing. */
    static BufferedImage shrink(BufferedImage image, int maxWidth, int maxHeight) {
        int sourceWidth = image.getWidth();
        int sourceHeight = image.getHeight();
        int width = Math.max(1, Math.min(sourceWidth, maxWidth));
        int height = Math.max(1, Math.min(sourceHeight, maxHeight));
        if (width == sourceWidth && height == sourceHeight) {
            return image;
        }
        int[] source = image.getRGB(0, 0, sourceWidth, sourceHeight, null, 0, sourceWidth);
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        double stepX = (double) sourceWidth / width;
        double stepY = (double) sourceHeight / height;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                result.setRGB(x, y, average(source, sourceWidth, sourceHeight,
                        x * stepX, (x + 1) * stepX, y * stepY, (y + 1) * stepY));
            }
        }
        return result;
    }

    private static int average(int[] source, int sourceWidth, int sourceHeight,
            double left, double right, double top, double bottom) {
        double alpha = 0;
        double red = 0;
        double green = 0;
        double blue = 0;
        for (int y = (int) top; y < Math.min(sourceHeight, bottom); y++) {
            double rowWeight = Math.min(y + 1, bottom) - Math.max(y, top);
            for (int x = (int) left; x < Math.min(sourceWidth, right); x++) {
                int pixel = source[y * sourceWidth + x];
                // Weight colour by opacity, or transparent black would darken the edges.
                double weight = rowWeight * (Math.min(x + 1, right) - Math.max(x, left)) * (pixel >>> 24);
                alpha += weight;
                red += weight * (pixel >> 16 & 255);
                green += weight * (pixel >> 8 & 255);
                blue += weight * (pixel & 255);
            }
        }
        if (alpha == 0) {
            return 0;
        }
        int opacity = (int) Math.min(255, Math.round(alpha / ((right - left) * (bottom - top))));
        return opacity << 24 | channel(red / alpha) << 16 | channel(green / alpha) << 8 | channel(blue / alpha);
    }

    private static int channel(double value) {
        return (int) Math.min(255, Math.round(value));
    }
}
