package dev.minetex.signsmoke;

import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.world.item.DyeColor;

/** Expected colours taken from vanilla, independent of the production renderer. */
final class SignColors {
    private SignColors() {}

    static int dark(DyeColor dye, boolean glowing) {
        return glowing && dye == DyeColor.BLACK ? blackOutline() : AbstractSignRenderer.DARK_TEXT_COLORS.pick(dye);
    }

    /** Private in vanilla. Reading it keeps the check independent of MineTeX's copy. */
    private static int blackOutline() {
        try {
            var field = AbstractSignRenderer.class.getDeclaredField("BLACK_TEXT_OUTLINE_COLOR");
            field.setAccessible(true);
            return field.getInt(null);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    static int glowing(DyeColor dye) { return AbstractSignRenderer.BRIGHT_TEXT_COLORS.pick(dye); }
}
