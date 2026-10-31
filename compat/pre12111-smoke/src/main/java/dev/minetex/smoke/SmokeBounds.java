package dev.minetex.smoke;

/** Measured glyph bounds independent of Minecraft's navigation API. */
record SmokeBounds(int x, int y, int width, int height) {
    int top() {
        return y;
    }

    int bottom() {
        // ScreenRectangle.bottom() is exclusive; its direction-based getter differs.
        return y + height;
    }
}
