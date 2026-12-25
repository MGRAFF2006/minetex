package dev.minetex.signsmoke;

import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.SignText;

/** Expected colours taken from vanilla, independent of the production renderer. */
final class SignColors {
    private SignColors() {}

    static int dark(DyeColor dye, boolean glowing) {
        return AbstractSignRenderer.getDarkColor(SignText.EMPTY.withColor(dye).withGlowingText(glowing));
    }

    static int glowing(DyeColor dye) { return dye.getTextColor(); }
}
