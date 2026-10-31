package dev.minetex.smoke;

import net.minecraft.client.GuiMessage;
import net.minecraft.network.chat.MessageSignature;

/** Minecraft 1.19.2 exposes the raw signature through headerSignature(). */
final class SmokeMessages {
    private SmokeMessages() {}

    static MessageSignature signature(GuiMessage message) {
        return message.headerSignature();
    }
}
