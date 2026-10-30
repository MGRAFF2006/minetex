package dev.minetex.smoke;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** The public font overload before Minecraft 1.19.4 uses a see-through boolean. */
final class SmokeVertexDraw {
    private SmokeVertexDraw() {}

    static void draw(Font font, FormattedCharSequence text, int x, int y,
            int color, boolean shadow, MultiBufferSource buffers) {
        font.drawInBatch(text, x, y, color, shadow, new Matrix4f(), buffers,
                false, 0, LightTexture.FULL_BRIGHT);
    }
}
