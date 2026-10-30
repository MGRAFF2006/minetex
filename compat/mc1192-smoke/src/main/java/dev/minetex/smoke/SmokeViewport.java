package dev.minetex.smoke;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;

/** Check measured glyph vertices in the actual GUI pose, in addition to chat-local layout. */
public final class SmokeViewport {
    private SmokeViewport() {}

    public static void checkDraw(Font font, FormattedCharSequence text, int x, int y,
            int color, PoseStack pose) {
        SmokeBounds bounds = SmokeGeometry.bounds(font, text, x, y, color, true);
        var window = Minecraft.getInstance().getWindow();
        requireVisible(bounds, pose.last().pose(), window.getGuiScaledWidth(), window.getGuiScaledHeight());
    }

    static void requireVisible(SmokeBounds bounds, Matrix4f pose, int width, int height) {
        for (int x : new int[]{bounds.x(), bounds.x() + bounds.width()}) {
            for (int y : new int[]{bounds.top(), bounds.bottom()}) {
                Vector4f point = new Vector4f(x, y, 0, 1);
                point.transform(pose);
                float screenX = point.x() / point.w();
                float screenY = point.y() / point.w();
                if (!Float.isFinite(point.w()) || point.w() == 0
                        || !Float.isFinite(screenX) || !Float.isFinite(screenY)
                        || screenX < 0 || screenX > width || screenY < 0 || screenY > height) {
                    throw new IllegalStateException("MINETEX_SMOKE FAIL: transformed chat glyph bounds outside viewport: "
                            + bounds + " -> " + screenX + "," + screenY + " in " + width + "x" + height);
                }
            }
        }
    }
}
