package dev.minetex.smoke;

import net.minecraft.client.GuiMessage;
import net.minecraft.network.chat.MessageSignature;

/** Preserve the raw signature object across message-record accessor names. */
final class SmokeMessages {
    private SmokeMessages() {}

    static MessageSignature signature(GuiMessage message) {
        return message.signature();
    }
}
