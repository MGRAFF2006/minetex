package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.ChatComponent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    // Scoped native field reads only; the saved player option is never written.
    @Redirect(method = {"render(Lcom/mojang/blaze3d/vertex/PoseStack;I)V",
            "getClickedComponentStyleAt(DD)Lnet/minecraft/network/chat/Style;"},
            at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
                    target = "Lnet/minecraft/client/Options;chatLineSpacing:D"), require = 2, allow = 2)
    private double minetex$equationSpacing(Options options) {
        double spacing = options.chatLineSpacing;
        return FormulaGlyphs.hasFormulas() ? Math.max(1.0, spacing) : spacing;
    }

    @Inject(method = "clearMessages", at = @At("RETURN"))
    private void minetex$clearFormulaTextures(boolean clearHistory, CallbackInfo callback) {
        FormulaGlyphs.clear();
    }
}
