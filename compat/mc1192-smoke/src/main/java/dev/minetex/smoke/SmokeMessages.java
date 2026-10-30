package dev.minetex.smoke;

import dev.minetex.smoke.mixin.ChatAccessor;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.util.FormattedCharSequence;

/** Direct native message access; raw snapshots remain lists of the actual game records. */
final class SmokeMessages {
    static final String SOURCE_TEXT = "Signed source retained: \\(x^2\\)";
    static final Component SOURCE = Component.literal(SOURCE_TEXT);
    private static final MessageSignature SIGNATURE = new MessageSignature(new byte[256]);
    private static final byte[] SIGNATURE_BYTES = SIGNATURE.bytes().clone();

    private SmokeMessages() {}

    static Component content(Object message) {
        return ((GuiMessage) message).content();
    }

    static List<FormattedCharSequence> lines(ChatComponent chat) {
        return ((ChatAccessor) chat).minetexSmoke$lines().stream().map(GuiMessage.Line::content).toList();
    }

    static void addSource(ChatComponent chat) {
        chat.addMessage(SOURCE, SIGNATURE, GuiMessageTag.chatNotSecure());
    }

    static boolean sourceMetadataIntact(Object message) {
        GuiMessage signed = (GuiMessage) message;
        return content(signed) == SOURCE && content(signed).getString().equals(SOURCE_TEXT)
                && signature(signed) == SIGNATURE && Arrays.equals(SIGNATURE.bytes(), SIGNATURE_BYTES);
    }

    static void copy(ChatComponent chat, Object message) {
        GuiMessage raw = (GuiMessage) message;
        chat.addMessage(raw.content(), signature(raw), raw.tag());
    }

    private static MessageSignature signature(GuiMessage message) {
        return message.headerSignature();
    }
}
