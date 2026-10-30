package dev.minetex.smoke.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minetex.smoke.SmokeHarness;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiComponent.class)
abstract class DrawObserverMixin {
    @Inject(method = "drawString(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;III)V", at = @At("HEAD"))
    private static void minetexSmoke$drawnRow(PoseStack pose, Font font, FormattedCharSequence text,
            int x, int y, int color, CallbackInfo callback) {
        SmokeHarness.recordDraw(font, text, x, y, color, true);
    }
}
