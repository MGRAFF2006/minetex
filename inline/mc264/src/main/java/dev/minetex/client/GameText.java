package dev.minetex.client;

import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.SignText;

/** Vanilla text access whose signatures changed in Minecraft 26.4. */
public final class GameText {
    // Private in AbstractSignRenderer.
    private static final int BLACK_TEXT_OUTLINE_COLOR = -988212;

    private GameText() {}

    /** Keeps vanilla's bound on the number of text runs. */
    public static void forEachRun(FormattedText text, BiConsumer<Style, String> run) {
        text.visitWithoutResult((style, contents) -> {
            run.accept(style, contents);
            return Optional.empty();
        }, Style.EMPTY);
    }

    /** Ordinary sign text, or the outline of glowing text. */
    public static int darkSignColor(SignText sign) {
        return sign.hasGlowingText() && sign.getColor() == DyeColor.BLACK
                ? BLACK_TEXT_OUTLINE_COLOR : AbstractSignRenderer.DARK_TEXT_COLORS.pick(sign.getColor());
    }

    public static int glowingSignColor(SignText sign) {
        return AbstractSignRenderer.BRIGHT_TEXT_COLORS.pick(sign.getColor());
    }
}
