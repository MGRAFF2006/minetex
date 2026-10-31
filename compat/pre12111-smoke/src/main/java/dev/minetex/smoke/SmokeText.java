package dev.minetex.smoke;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;

/** Direct literal construction for the native component API. */
final class SmokeText {
    private SmokeText() {}

    static MutableComponent literal(String text) {
        return Component.literal(text);
    }
}
