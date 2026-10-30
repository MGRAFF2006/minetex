package dev.minetex.client.mixin;

import dev.minetex.client.FormulaText;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChatComponent.class)
abstract class GuiMessageMixin {
    @ModifyArg(method = "addMessage(Lnet/minecraft/network/chat/Component;IIZ)V",
            at = @At(value = "INVOKE", target =
                    "Lnet/minecraft/client/gui/components/ComponentRenderUtils;wrapComponents(Lnet/minecraft/network/chat/Component;ILnet/minecraft/client/gui/Font;ZZ)Ljava/util/List;"), index = 0)
    private Component minetex$displayMath(Component text) {
        return FormulaText.render(text);
    }
}
