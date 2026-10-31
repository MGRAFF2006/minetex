package dev.minetex.client;

import java.util.Optional;

/** Four source rows sharing the vanilla sign height, without scaling their text. */
public final class SignRowLayout {
    private SignRowLayout() {}

    /**
     * Bounds are relative to each row's draw origin and include effects and the worst outline.
     * Only exactly empty source rows donate space. A successful converted face may move baselines.
     */
    public static Optional<int[]> place(int nativeLineHeight, int[] tops, int[] bottoms,
            boolean[] exactlyEmpty) {
        if ((nativeLineHeight != 9 && nativeLineHeight != 10)
                || tops == null || bottoms == null || exactlyEmpty == null
                || tops.length != 4 || bottoms.length != 4 || exactlyEmpty.length != 4) {
            return Optional.empty();
        }

        long faceHeight = 4L * nativeLineHeight;
        long needed = 0;
        int emptyRows = 0;
        long[] heights = new long[4];
        for (int row = 0; row < 4; row++) {
            if (bottoms[row] < tops[row]) {
                return Optional.empty();
            }
            if (exactlyEmpty[row]) {
                emptyRows++;
            } else {
                heights[row] = Math.max(nativeLineHeight, (long) bottoms[row] - tops[row]);
                needed += heights[row];
                if (needed > faceHeight) {
                    return Optional.empty();
                }
            }
        }

        long remaining = faceHeight - needed;
        if (emptyRows == 0 && remaining != 0) {
            return Optional.empty();
        }
        long spacer = emptyRows == 0 ? 0 : remaining / emptyRows;
        long extraPixels = emptyRows == 0 ? 0 : remaining % emptyRows;
        long cursor = -2L * nativeLineHeight;
        int[] drawYs = new int[4];
        for (int row = 0; row < 4; row++) {
            long drawY = cursor - tops[row];
            if (drawY < Integer.MIN_VALUE || drawY > Integer.MAX_VALUE) {
                return Optional.empty();
            }
            drawYs[row] = (int) drawY;
            if (exactlyEmpty[row]) {
                heights[row] = spacer;
                if (extraPixels > 0) {
                    heights[row]++;
                    extraPixels--;
                }
            }
            cursor += heights[row];
        }
        return Optional.of(drawYs);
    }
}
