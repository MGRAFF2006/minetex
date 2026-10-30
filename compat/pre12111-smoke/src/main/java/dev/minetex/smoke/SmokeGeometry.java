package dev.minetex.smoke;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.util.FormattedCharSequence;

/** Native prepared-text geometry for Minecraft versions that expose it. */
final class SmokeGeometry {
    private SmokeGeometry() {}

    static ScreenRectangle bounds(Font font, FormattedCharSequence text, int x, int y,
            int color, boolean shadow) {
        return font.prepareText(text, x, y, color, shadow, 0).bounds();
    }
}
