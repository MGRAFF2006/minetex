package dev.minetex.smoke;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;

/** Observe actual native glyph vertices, including style effects and shadow geometry. */
final class SmokeGeometry {
    private SmokeGeometry() {}

    static ScreenRectangle bounds(Font font, FormattedCharSequence text, int x, int y,
            int color, boolean shadow) {
        Bounds vertices = new Bounds();
        MultiBufferSource buffers = renderType -> vertices;
        // The shared fixture compares chat-local coordinates, before the GUI pose transform.
        font.drawInBatch(text, x, y, color, shadow, new Matrix4f(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        return vertices.rectangle();
    }

    private static final class Bounds implements VertexConsumer {
        private float minX = Float.POSITIVE_INFINITY;
        private float minY = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY;
        private float maxY = Float.NEGATIVE_INFINITY;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        ScreenRectangle rectangle() {
            if (!Float.isFinite(minX) || !Float.isFinite(minY)
                    || !Float.isFinite(maxX) || !Float.isFinite(maxY)) {
                throw new IllegalStateException("Native font emitted no finite vertices for a smoke row");
            }
            int left = (int) Math.floor(minX);
            int top = (int) Math.floor(minY);
            int right = (int) Math.ceil(maxX);
            int bottom = (int) Math.ceil(maxY);
            return new ScreenRectangle(left, top, right - left, bottom - top);
        }
    }
}
