package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.ChatComponent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow public abstract int getHeight();

    // Cover draw positions and mouse hit testing without changing the player's saved option.
    @Redirect(method = "*", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/Options;chatLineSpacing:D"))
    private double minetex$equationSpacing(Options options) {
        double spacing = options.chatLineSpacing;
        return FormulaGlyphs.hasFormulas() ? Math.max(1.0, spacing) : spacing;
    }

    @Inject(method = "getLinesPerPage", at = @At("RETURN"), cancellable = true)
    private void minetex$equationPageHeight(CallbackInfoReturnable<Integer> callback) {
        if (FormulaGlyphs.hasFormulas()) {
            double spacing = Math.max(1.0, minecraft.options.chatLineSpacing);
            int lineHeight = Math.max(18, (int) (9.0 * (spacing + 1.0)));
            callback.setReturnValue(Math.min(callback.getReturnValue(), getHeight() / lineHeight));
        }
    }

    @Inject(method = "clearMessages", at = @At("RETURN"))
    private void minetex$clearFormulaTextures(boolean clearHistory, CallbackInfo callback) {
        FormulaGlyphs.clear();
    }
}
