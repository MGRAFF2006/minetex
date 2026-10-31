package dev.minetex.smoke;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.ChatComponent;

/** Case-based queries of the real native page hook; option writes here are isolated test setup. */
final class SmokePagination {
    private static boolean plainChecked;
    private static boolean formulaChecked;
    private static boolean clearChecked;
    private static final double[] SPACING = {0.0, 0.5, 1.0};
    private static final int[] NATIVE_PAGES = {20, 14, 11};
    private static final int[] FORMULA_PAGES = {10, 10, 11};

    private SmokePagination() {}

    static void check(Minecraft minecraft) {
        boolean formulas = FormulaGlyphs.hasFormulas();
        if (!plainChecked && formulas) {
            throw new IllegalStateException("Pagination probe must observe the native plain-chat baseline first");
        }
        String stage;
        if (!plainChecked) {
            minecraft.options.chatHeightFocused().set(1.0);
            stage = "plain";
        } else if (formulas && !formulaChecked) {
            stage = "formula";
        } else if (!formulas && formulaChecked && !clearChecked) {
            stage = "clear";
        } else {
            return;
        }
        OptionInstance<Double> option = minecraft.options.chatLineSpacing();
        double original = option.get();
        ChatComponent chat = minecraft.gui.getChat();
        try {
            for (int index = 0; index < SPACING.length; index++) {
                option.set(SPACING[index]);
                int expected = formulas ? FORMULA_PAGES[index] : NATIVE_PAGES[index];
                int actual = chat.getLinesPerPage();
                if (actual != expected || option != minecraft.options.chatLineSpacing()
                        || Double.compare(option.get(), SPACING[index]) != 0) {
                    throw new IllegalStateException("MINETEX_SMOKE FAIL: " + stage + " native page budget at spacing "
                            + SPACING[index] + ": expected " + expected + ", actual " + actual);
                }
                if (SPACING[index] == 1.0 && actual != NATIVE_PAGES[index]) {
                    throw new IllegalStateException("Already adequate spacing must retain the native page count");
                }
            }
        } finally {
            option.set(original);
        }
        if (option != minecraft.options.chatLineSpacing() || Double.compare(option.get(), original) != 0) {
            throw new IllegalStateException("Pagination fixture did not restore its spacing setup");
        }
        if (stage.equals("plain")) plainChecked = true;
        if (stage.equals("formula")) {
            SmokeMessages.checkNativeIdRefresh(minecraft);
            formulaChecked = true;
        }
        if (stage.equals("clear")) clearChecked = true;
        System.out.println("MINETEX_SMOKE actual pagination " + stage
                + " cases 0/0.5/1.0 passed; original OptionInstance/value restored");
    }
}
