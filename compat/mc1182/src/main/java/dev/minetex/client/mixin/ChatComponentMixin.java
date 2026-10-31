package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.Options;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.ChatComponent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    @Shadow @Final private Minecraft minecraft;

    @Shadow
    private void removeById(int id) {
        throw new AssertionError("Mixin shadow must be replaced by the native method");
    }

    @Redirect(method = "addMessage(Lnet/minecraft/network/chat/Component;IIZ)V",
            at = @At(value = "INVOKE", target =
                    "Lnet/minecraft/client/gui/components/ChatComponent;removeById(I)V"), require = 1, allow = 1)
    private void minetex$preserveRawIdsOnRefresh(ChatComponent receiver, int id,
            Component component, int sourceId, int addedTime, boolean refresh) {
        // Both exact game jars load `this` as the original receiver at this single call site.
        // Refresh rebuilds only trimmed lines; fresh insertion retains native ID replacement.
        if (!refresh) {
            removeById(id);
        }
    }

    // Scoped native field reads only; the saved player option is never written.
    @Redirect(method = {"render(Lcom/mojang/blaze3d/vertex/PoseStack;I)V",
            "getClickedComponentStyleAt(DD)Lnet/minecraft/network/chat/Style;"},
            at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
                    target = "Lnet/minecraft/client/Options;chatLineSpacing:D"), require = 4, allow = 4)
    private double minetex$equationSpacing(Options options) {
        double spacing = options.chatLineSpacing;
        return FormulaGlyphs.hasFormulas() ? Math.max(1.0, spacing) : spacing;
    }

    @Inject(method = "getLinesPerPage", at = @At("RETURN"), cancellable = true)
    private void minetex$equationPageHeight(CallbackInfoReturnable<Integer> callback) {
        if (FormulaGlyphs.hasFormulas()) {
            double savedSpacing = minecraft.options.chatLineSpacing;
            int nativePages = callback.getReturnValue();
            // getHeight already accounts for the saved spacing; preserve that native pixel budget.
            int pages = (int) Math.floor(nativePages * (savedSpacing + 1.0)
                    / (Math.max(1.0, savedSpacing) + 1.0));
            callback.setReturnValue(Math.min(nativePages, pages));
        }
    }

    @Inject(method = "clearMessages", at = @At("RETURN"))
    private void minetex$clearFormulaTextures(boolean clearHistory, CallbackInfo callback) {
        FormulaGlyphs.clear();
    }
}
