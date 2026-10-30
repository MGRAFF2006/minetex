package dev.minetex.client;

import dev.minetex.core.MathParser;
import java.util.Iterator;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextComponent;

/** Flatten resolved styles into new display components; raw mutable styles are never edited. */
public final class FormulaText {
    private FormulaText() {}

    public static Component render(Component original) {
        Component result = new TextComponent("");
        boolean changed = false;
        Iterator<Component> components = original.flatStream().iterator();
        while (components.hasNext()) {
            Component component = components.next();
            for (MathParser.Segment segment : MathParser.parse(component.getContents())) {
                Style style = component.getStyle().flatCopy();
                String text = segment.text();
                if (segment.isMath()) {
                    Optional<Character> code = FormulaGlyphs.register(segment.latex());
                    if (code.isPresent()) {
                        style.setBold(false).setItalic(false).setObfuscated(false);
                        if (style.getHoverEvent() == null) {
                            style.setHoverEvent(new HoverEvent(
                                    HoverEvent.Action.SHOW_TEXT, new TextComponent(segment.text())));
                        }
                        text = String.valueOf(code.get());
                        changed = true;
                    }
                }
                result.append(new TextComponent(text).setStyle(style));
            }
        }
        return changed ? result : original;
    }
}
