package dev.minetex.smoke;

import com.mojang.math.Matrix4f;

/** Exercises the actual target helper against the real legacy matrix implementation. */
final class SmokeViewportProbe {
    private static int cases;

    private static void accepted(SmokeBounds bounds, Matrix4f pose, int width, int height) {
        SmokeViewport.requireVisible(bounds, pose, width, height);
        cases++;
    }

    private static void rejected(String label, SmokeBounds bounds, Matrix4f pose) {
        try {
            SmokeViewport.requireVisible(bounds, pose, 640, 360);
            throw new AssertionError("Expected viewport rejection: " + label);
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().contains("transformed chat glyph bounds outside viewport")) {
                throw expected;
            }
            cases++;
        }
    }

    public static void main(String[] args) {
        Matrix4f identity = new Matrix4f();
        identity.setIdentity();
        SmokeBounds row = new SmokeBounds(0, -17, 160, 9);
        rejected("old identity caller", row, identity);
        rejected("chat translation without native GUI caller", row, Matrix4f.createTranslateMatrix(4, 8, 0));
        accepted(row, Matrix4f.createTranslateMatrix(4, 360 - 48 + 8, 0), 640, 360);
        accepted(new SmokeBounds(0, -188, 120, 17), Matrix4f.createTranslateMatrix(4, 240 - 48 + 8, 0), 427, 240);
        accepted(new SmokeBounds(0, 0, 640, 360), identity, 640, 360);
        accepted(new SmokeBounds(0, 350, 20, 10), identity, 640, 360);
        rejected("left edge", new SmokeBounds(-1, 0, 20, 20), identity);
        rejected("right edge", new SmokeBounds(630, 0, 11, 20), identity);
        rejected("top edge", new SmokeBounds(0, -1, 20, 20), identity);
        rejected("bottom edge", new SmokeBounds(0, 350, 20, 11), identity);
        rejected("NaN transform", row, Matrix4f.createTranslateMatrix(Float.NaN, 8, 0));
        rejected("infinite transform", row, Matrix4f.createTranslateMatrix(4, Float.POSITIVE_INFINITY, 0));
        rejected("zero homogeneous coordinate", row, new Matrix4f());
        System.out.println("PASS actual SmokeViewport helper: " + cases
                + " cases; old caller RED, native caller GREEN, rescale, exact edges, clipping and nonfinite transforms.");
    }
}
