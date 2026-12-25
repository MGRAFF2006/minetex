package dev.minetex.client;

import net.minecraft.client.Minecraft;

/** The player's chat text scale, a plain field before Minecraft 1.19. */
final class ChatScale {
    private ChatScale() {}

    static double get() {
        return Minecraft.getInstance().options.chatScale;
    }
}
