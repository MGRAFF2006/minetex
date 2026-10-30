package dev.minetex.smoke;

import dev.minetex.smoke.mixin.ChatAccessor;
import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Minecraft 1.19 stores GUI message IDs, with no signature/tag attachment. */
final class SmokeMessages {
    static final String SOURCE_TEXT = "Source retained: \\(x^2\\)";
    static final Component SOURCE = Component.literal(SOURCE_TEXT);
    private static final int SOURCE_ID = 73;

    private SmokeMessages() {}

    static Component content(Object message) {
        return (Component) ((GuiMessage) message).getMessage();
    }

    static List<FormattedCharSequence> lines(ChatComponent chat) {
        return ((ChatAccessor) chat).minetexSmoke$lines().stream()
                .map(message -> (FormattedCharSequence) ((GuiMessage) message).getMessage()).toList();
    }

    static void addSource(ChatComponent chat) {
        ((ChatAccessor) chat).minetexSmoke$addMessage(SOURCE, SOURCE_ID);
    }

    static boolean sourceMetadataIntact(Object message) {
        return ((GuiMessage) message).getId() == SOURCE_ID
                && content(message) == SOURCE && content(message).getString().equals(SOURCE_TEXT);
    }

    static void copy(ChatComponent chat, Object message) {
        GuiMessage raw = (GuiMessage) message;
        ((ChatAccessor) chat).minetexSmoke$addMessage(content(raw), raw.getId());
    }
}
