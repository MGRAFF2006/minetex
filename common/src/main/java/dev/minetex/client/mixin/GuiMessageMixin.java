package dev.minetex.client.mixin;

import dev.minetex.client.FormulaText;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GuiMessage.class)
abstract class GuiMessageMixin {
    @ModifyArg(method = "splitLines", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/FormattedText;ILnet/minecraft/client/gui/Font;)Ljava/util/List;"), index = 0)
    private FormattedText minetex$displayMath(FormattedText text) {
        return FormulaText.render(text);
    }
}
