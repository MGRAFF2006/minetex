package dev.minetex.smoke;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;

/** Direct literal construction for the native component API. */
final class SmokeText {
    private SmokeText() {}

    static MutableComponent literal(String text) {
        return new TextComponent(text);
    }
}
