package dev.minetex.signsmoke;

import dev.minetex.client.SignRowLayout;
import java.util.Arrays;

/** Standalone geometry contracts; these synthetic envelopes do not prove game rendering. */
public final class SignRowLayoutProbe {
    private static int checks;

    private SignRowLayoutProbe() {}

    public static void main(String[] args) {
        nativeMinimumHeight();
        negativeBearing();
        exactHangingFit();
        crowdedFacesFallBack();
        convertedProseMayMove();
        deterministicEmptySpacers();
        nonemptyWhitespaceKeepsItsRow();
        invalidBoundsFallBack();
        inputsRemainUnchanged();
        System.out.println("PASS SignRowLayout: " + checks + " geometry contract checks; game rendering unverified");
    }

    private static void nativeMinimumHeight() {
        int[] tops = {0, 0, 0, 0};
        int[] bottoms = {8, 8, 8, 8};
        boolean[] empty = {false, false, false, false};
        expect(10, tops, bottoms, empty, new int[]{-20, -10, 0, 10},
                "short prose still receives native standing-sign rows");
        expect(9, tops, bottoms, empty, new int[]{-18, -9, 0, 9},
                "short prose still receives native hanging-sign rows");
    }

    private static void negativeBearing() {
        // A 16px formula starts four pixels above its draw origin. Three blank rows get 8px each.
        expect(10, new int[]{-4, 0, 0, 0}, new int[]{12, 0, 0, 0},
                new boolean[]{false, true, true, true}, new int[]{-16, -4, 4, 12},
                "negative formula bearing stays within the top of the face");
    }

    private static void exactHangingFit() {
        // Two outlined 16px formulas occupy [-18,0] and [0,18]; both blanks have zero height.
        expect(9, new int[]{-5, 0, -5, 0}, new int[]{13, 0, 13, 0},
                new boolean[]{false, true, false, true}, new int[]{-13, 0, 5, 18},
                "two 18px outline envelopes exactly fill a hanging sign");
    }

    private static void crowdedFacesFallBack() {
        for (int lineHeight : new int[]{9, 10}) {
            reject(lineHeight, new int[]{-4, -4, -4, -4}, new int[]{12, 12, 12, 12},
                    new boolean[]{false, false, false, false},
                    "four 16px rows cannot fit, regardless of fraction/script/integral/matrix content");
            reject(lineHeight, new int[]{-5, 0, 0, 0}, new int[]{13, 9, 9, 9},
                    new boolean[]{false, false, false, false},
                    "one outlined formula cannot borrow from three nonempty prose rows");
        }
    }

    private static void convertedProseMayMove() {
        // Heights 10+18+10 leave 2px for the last blank. The third source baseline moves from 0 to 8.
        expect(10, new int[]{0, -5, 0, 0}, new int[]{9, 13, 9, 0},
                new boolean[]{false, false, false, true}, new int[]{-20, -5, 8, 18},
                "converted face reflows prose without shrinking it");
    }

    private static void deterministicEmptySpacers() {
        // After an 18px formula, 22px remain: the three original blanks receive 8,7,7.
        expect(10, new int[]{-5, 0, 0, 0}, new int[]{13, 0, 0, 0},
                new boolean[]{false, true, true, true}, new int[]{-15, -2, 6, 13},
                "earliest empty source row receives the remainder pixel");
        expect(10, new int[]{0, 0, 0, -5}, new int[]{0, 0, 0, 13},
                new boolean[]{true, true, true, false}, new int[]{-20, -12, -5, 7},
                "leading empty rows keep source order while a final formula stays inside the face");
        expect(10, new int[]{-5, -5, 0, 0}, new int[]{13, 13, 0, 0},
                new boolean[]{false, false, true, true}, new int[]{-15, 3, 16, 18},
                "adjacent formulas remain ordered and both trailing blanks receive 2px");
    }

    private static void nonemptyWhitespaceKeepsItsRow() {
        // The caller marked the first source row nonempty (for example a space); it retains 10px.
        expect(10, new int[]{0, -5, 0, 0}, new int[]{9, 13, 0, 9},
                new boolean[]{false, false, true, false}, new int[]{-20, -5, 8, 10},
                "a nonempty zero-ink source row is not donated");
    }

    private static void invalidBoundsFallBack() {
        int[] tops = {0, 0, 0, 0};
        int[] bottoms = {9, 9, 9, 9};
        boolean[] empty = {false, false, false, false};
        for (int invalidHeight : new int[]{Integer.MIN_VALUE, -1, 0, 8, 11, Integer.MAX_VALUE}) {
            reject(invalidHeight, tops, bottoms, empty, "unsupported native row height falls back");
        }
        reject(10, null, bottoms, empty, "missing top bounds fall back");
        reject(10, tops, null, empty, "missing bottom bounds fall back");
        reject(10, tops, bottoms, null, "missing source emptiness falls back");
        reject(10, new int[3], bottoms, empty, "a sign must have four top bounds");
        reject(10, tops, new int[5], empty, "a sign must have four bottom bounds");
        reject(10, tops, bottoms, new boolean[3], "a sign must have four source rows");
        reject(10, new int[]{1, 0, 0, 0}, new int[]{0, 9, 9, 9}, empty,
                "inverted nonempty bounds fall back");
        reject(10, new int[]{1, 0, 0, 0}, new int[]{0, 9, 9, 9},
                new boolean[]{true, false, false, false}, "malformed empty-row bounds also fall back");
        reject(10, new int[]{Integer.MIN_VALUE, 0, 0, 0}, new int[]{Integer.MAX_VALUE, 9, 9, 9}, empty,
                "extreme bounds cannot overflow into an apparently fitting height");
        reject(10, new int[]{Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE},
                new int[]{Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE}, empty,
                "draw-origin overflow falls back even when envelope height is zero");
        reject(10, new int[]{Integer.MAX_VALUE, 0, 0, 0}, new int[]{Integer.MAX_VALUE, 9, 9, 9}, empty,
                "negative draw-origin overflow falls back");
    }

    private static void inputsRemainUnchanged() {
        int[] tops = {-5, 0, 0, 0};
        int[] bottoms = {13, 0, 0, 0};
        boolean[] empty = {false, true, true, true};
        SignRowLayout.place(10, tops, bottoms, empty).orElseThrow();
        require(Arrays.equals(tops, new int[]{-5, 0, 0, 0})
                        && Arrays.equals(bottoms, new int[]{13, 0, 0, 0})
                        && Arrays.equals(empty, new boolean[]{false, true, true, true}),
                "allocation preserves the caller's prepared bounds and source classification");
    }

    private static void expect(int lineHeight, int[] tops, int[] bottoms, boolean[] empty,
            int[] expected, String description) {
        int[] placed = SignRowLayout.place(lineHeight, tops, bottoms, empty)
                .orElseThrow(() -> new AssertionError(description + ": unexpected fallback"));
        require(Arrays.equals(placed, expected), description + ": expected " + Arrays.toString(expected)
                + ", received " + Arrays.toString(placed));
        long previousBottom = -2L * lineHeight;
        for (int row = 0; row < 4; row++) {
            if (empty[row]) { continue; }
            long top = (long) placed[row] + tops[row];
            long bottom = (long) placed[row] + bottoms[row];
            require(top >= previousBottom && top >= -2L * lineHeight && bottom <= 2L * lineHeight,
                    description + ": ordered envelopes fit the whole face");
            previousBottom = bottom;
        }
    }

    private static void reject(int lineHeight, int[] tops, int[] bottoms, boolean[] empty, String description) {
        require(SignRowLayout.place(lineHeight, tops, bottoms, empty).isEmpty(), description);
    }

    private static void require(boolean condition, String description) {
        checks++;
        if (!condition) { throw new AssertionError(description); }
    }
}
