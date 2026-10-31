package dev.minetex.smoke;

import dev.minetex.smoke.mixin.ChatAccessor;
import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.util.FormattedCharSequence;

/** Minecraft 1.18.2 stores GUI message IDs, with no signature/tag attachment. */
final class SmokeMessages {
    static final String SOURCE_TEXT = "Source retained: \\(x^2\\)";
    static final Component SOURCE = new TextComponent(SOURCE_TEXT);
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

    static void checkNativeIdRefresh(Minecraft minecraft) {
        for (boolean math : new boolean[]{false, true}) {
            ChatComponent temporary = new ChatComponent(minecraft);
            ChatAccessor accessor = (ChatAccessor) temporary;
            int id = math ? 92 : 91;
            Component old = new TextComponent("old native ID");
            String original = math ? "replacement native ID \\(x^2\\)" : "replacement native ID";
            Component replacement = new TextComponent(original);
            accessor.minetexSmoke$addMessage(old, id);
            Object previous = accessor.minetexSmoke$messages().get(0);
            accessor.minetexSmoke$addMessage(replacement, id);
            List<?> snapshot = List.copyOf(accessor.minetexSmoke$messages());
            check(snapshot.size() == 1 && snapshot.get(0) != previous,
                    "fresh same-ID insertion replaces the old native record");
            GuiMessage raw = (GuiMessage) snapshot.get(0);
            check(content(raw) == replacement && raw.getId() == id,
                    "fresh replacement preserves its supplied component and ID");
            int addedTime = raw.getAddedTime();
            temporary.rescaleChat();
            check(accessor.minetexSmoke$messages().equals(snapshot)
                            && accessor.minetexSmoke$messages().get(0) == raw
                            && content(raw) == replacement && content(raw).getString().equals(original)
                            && raw.getId() == id && raw.getAddedTime() == addedTime,
                    "refresh preserves the exact native record/component/ID/time");
            check(!accessor.minetexSmoke$lines().isEmpty(), "refresh rebuilds actual trimmed lines");
            for (Object line : accessor.minetexSmoke$lines()) {
                check(((GuiMessage) line).getId() == id, "rebuilt trimmed records retain the native ID");
            }
            boolean[] equation = {false};
            StringBuilder display = new StringBuilder();
            lines(temporary).forEach(line -> line.accept((index, style, codepoint) -> {
                equation[0] |= codepoint == 0xfffc;
                display.appendCodePoint(codepoint);
                return true;
            }));
            check(!display.toString().contains("old native ID") && equation[0] == math,
                    "replacement rewraps actual plain/math display without stale lines");
        }
        System.out.println("MINETEX_SMOKE actual plain/math ID replacement and raw-record refresh identity passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("MINETEX_SMOKE FAIL: " + message);
        }
    }

}
