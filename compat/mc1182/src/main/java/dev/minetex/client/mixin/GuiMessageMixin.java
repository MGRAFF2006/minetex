package dev.minetex.client.mixin;

import dev.minetex.client.FormulaText;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChatComponent.class)
abstract class GuiMessageMixin {
    @ModifyArg(method = "addMessage(Lnet/minecraft/network/chat/Component;IIZ)V",
            at = @At(value = "INVOKE", target =
                    "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"), index = 0, require = 1, allow = 1)
    private FormattedText minetex$displayMath(FormattedText text) {
        return FormulaText.render(text);
    }
}
