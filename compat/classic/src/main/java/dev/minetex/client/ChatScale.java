package dev.minetex.client;

import net.minecraft.client.Minecraft;

/** The player's chat text scale. */
final class ChatScale {
    private ChatScale() {}

    static double get() {
        return Minecraft.getInstance().options.chatScale().get();
    }
}
