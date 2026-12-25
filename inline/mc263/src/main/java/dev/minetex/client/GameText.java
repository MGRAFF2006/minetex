package dev.minetex.client;

import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.level.block.entity.SignText;

/** Vanilla text access whose signatures changed in Minecraft 26.4. */
public final class GameText {
    private GameText() {}

    public static void forEachRun(FormattedText text, BiConsumer<Style, String> run) {
        text.visit((style, contents) -> {
            run.accept(style, contents);
            return Optional.empty();
        }, Style.EMPTY);
    }

    /** Ordinary sign text, or the outline of glowing text. */
    public static int darkSignColor(SignText sign) { return AbstractSignRenderer.getDarkColor(sign); }

    public static int glowingSignColor(SignText sign) { return sign.getColor().getTextColor(); }
}
