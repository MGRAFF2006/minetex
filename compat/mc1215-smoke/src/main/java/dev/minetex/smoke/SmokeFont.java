package dev.minetex.smoke;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

final class SmokeFont {
    static String version() {
        return net.minecraft.SharedConstants.getCurrentVersion().getId();
    }

    static boolean isFormula(Style style) {
        return style.getFont().getNamespace().equals("minetex");
    }

    static boolean exists(Style style) {
        return FormulaGlyphs.source(style.getFont()) != null;
    }

    static ResourceLocation id(Style style) {
        return style.getFont();
    }
}
