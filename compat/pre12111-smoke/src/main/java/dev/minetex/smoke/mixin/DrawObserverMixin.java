package dev.minetex.smoke.mixin;

import dev.minetex.smoke.SmokeHarness;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
abstract class DrawObserverMixin {
    @Inject(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", at = @At("HEAD"))
    private void minetexSmoke$drawnRow(Font font, FormattedCharSequence text, int x, int y,
            int color, boolean shadow, CallbackInfo callback) {
        SmokeHarness.recordDraw(font, text, x, y, color, shadow);
    }
}
