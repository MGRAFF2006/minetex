package dev.minetex.client;

import net.minecraft.client.gui.font.FontSet;

/** Minecraft 1.14.4 draws effects directly and has no white-glyph method. */
final class FormulaFontSet extends FormulaFontSetBase {
    FormulaFontSet(FontSet fallback) {
        super(fallback);
    }
}
