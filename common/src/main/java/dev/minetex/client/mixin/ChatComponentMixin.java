package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    // Vanilla computes draw spacing separately from pagination in getLineHeight.
    @ModifyVariable(method = "extractRenderState(Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;IILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;)V",
            at = @At("STORE"), ordinal = 0)
    private double minetex$equationDrawSpacing(double spacing) {
        return FormulaGlyphs.hasFormulas() ? Math.max(1.0, spacing) : spacing;
    }

    @Inject(method = "getLineHeight", at = @At("RETURN"), cancellable = true)
    private void minetex$equationLineHeight(CallbackInfoReturnable<Integer> callback) {
        if (FormulaGlyphs.hasFormulas()) {
            callback.setReturnValue(Math.max(18, callback.getReturnValue()));
        }
    }

    @Inject(method = "clearMessages", at = @At("RETURN"))
    private void minetex$clearFormulaTextures(boolean clearHistory, CallbackInfo callback) {
        FormulaGlyphs.clear();
    }
}
