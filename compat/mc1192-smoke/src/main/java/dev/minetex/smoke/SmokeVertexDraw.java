package dev.minetex.smoke;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FormattedCharSequence;
import com.mojang.math.Matrix4f;

/** Minecraft 1.19.2 uses the earlier matrix type and boolean font overload. */
final class SmokeVertexDraw {
    private SmokeVertexDraw() {}

    static void draw(Font font, FormattedCharSequence text, int x, int y,
            int color, boolean shadow, MultiBufferSource buffers) {
        Matrix4f pose = new Matrix4f();
        pose.setIdentity();
        font.drawInBatch(text, x, y, color, shadow, pose, buffers,
                false, 0, LightTexture.FULL_BRIGHT);
    }
}
