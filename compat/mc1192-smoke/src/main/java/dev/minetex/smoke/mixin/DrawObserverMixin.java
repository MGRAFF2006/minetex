package dev.minetex.smoke.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minetex.smoke.SmokeHarness;
import dev.minetex.smoke.SmokeViewport;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChatComponent.class)
abstract class DrawObserverMixin {
    @Redirect(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;I)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;drawShadow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/util/FormattedCharSequence;FFI)I"),
            require = 1, allow = 1)
    private int minetexSmoke$drawnRow(Font font, PoseStack pose, FormattedCharSequence text,
            float x, float y, int color) {
        // This exact chat call converts integer row coordinates to floats.
        if (x != (int) x || y != (int) y) {
            throw new IllegalStateException("Expected native chat row coordinates on the pixel grid");
        }
        SmokeHarness.recordDraw(font, text, (int) x, (int) y, color, true);
        SmokeViewport.checkDraw(font, text, (int) x, (int) y, color, pose);
        return font.drawShadow(pose, text, x, y, color);
    }
}
