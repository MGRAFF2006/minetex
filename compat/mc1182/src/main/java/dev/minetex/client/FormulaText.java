package dev.minetex.client;

import dev.minetex.core.MathParser;
import java.util.Optional;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;

/** Display-only conversion using the component API before Minecraft 1.19. */
public final class FormulaText {
    private FormulaText() {}

    public static FormattedText render(FormattedText original) {
        MutableComponent result = new TextComponent("");
        boolean[] changed = {false};
        original.visit((style, text) -> {
            for (MathParser.Segment segment : MathParser.parse(text)) {
                Style displayStyle = style;
                String displayText = segment.text();
                if (segment.isMath()) {
                    Optional<ResourceLocation> font = FormulaGlyphs.register(segment.latex());
                    if (font.isPresent()) {
                        displayStyle = style.withFont(font.get()).withBold(false)
                                .withItalic(false).withObfuscated(false);
                        if (style.getHoverEvent() == null) {
                            displayStyle = displayStyle.withHoverEvent(new HoverEvent(
                                    HoverEvent.Action.SHOW_TEXT, new TextComponent(segment.text())));
                        }
                        displayText = "\ufffc";
                        changed[0] = true;
                    }
                }
                result.append(new TextComponent(displayText).setStyle(displayStyle));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return changed[0] ? result : original;
    }
}
