package dev.minetex.client;

import dev.minetex.core.MathParser;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

/** Display-only conversion: stored chat, signatures and server text remain untouched. */
public final class FormulaText {
    private FormulaText() {}

    public static FormattedText render(FormattedText original) {
        return render(original, FormulaGlyphs::register);
    }

    public static FormattedText renderBook(FormattedText original, int maxFormulaWidth) {
        return render(original, source -> FormulaGlyphs.registerBook(source, maxFormulaWidth));
    }

    public static FormattedText renderSign(FormattedText original, int maxFormulaWidth) {
        return render(original, source -> FormulaGlyphs.registerSign(source, maxFormulaWidth));
    }

    private static FormattedText render(FormattedText original,
            Function<String, Optional<FontDescription>> register) {
        MutableComponent result = Component.empty();
        boolean[] changed = {false};
        original.visit((style, text) -> {
            for (MathParser.Segment segment : MathParser.parse(text)) {
                Style displayStyle = style;
                String displayText = segment.text();
                if (segment.isMath()) {
                    var font = register.apply(segment.latex());
                    if (font.isPresent()) {
                        displayStyle = style.withFont(font.get()).withBold(false)
                                .withItalic(false).withObfuscated(false);
                        if (style.getHoverEvent() == null) {
                            displayStyle = displayStyle.withHoverEvent(
                                    new HoverEvent.ShowText(Component.literal(segment.text())));
                        }
                        displayText = "\ufffc";
                        changed[0] = true;
                    }
                }
                result.append(Component.literal(displayText).setStyle(displayStyle));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return changed[0] ? result : original;
    }
}
