package dev.minetex.signsmoke;

import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.world.item.DyeColor;

/** Expected colours taken from vanilla, independent of the production renderer. */
final class SignColors {
    private SignColors() {}

    static int dark(DyeColor dye, boolean glowing) {
        return glowing && dye == DyeColor.BLACK ? -988212 : AbstractSignRenderer.DARK_TEXT_COLORS.pick(dye);
    }

    static int glowing(DyeColor dye) { return AbstractSignRenderer.BRIGHT_TEXT_COLORS.pick(dye); }
}
