package dev.minetex.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minetex.client.GameText;
import dev.minetex.client.SignInlineLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractSignRenderer.class)
abstract class SignRendererMixin {
    @Shadow @Final private Font font;

    @Inject(method = "submitSignText", at = @At("HEAD"), cancellable = true)
    private void minetex$submitMeasuredSign(SignRenderState state, PoseStack pose,
            SubmitNodeCollector collector, SignText sign, CallbackInfo callback) {
        var layout = SignInlineLayout.create(font, sign, state.isTextFilteringEnabled,
                state.maxTextLineWidth, state.textLineHeight);
        if (layout.isEmpty()) { return; }

        int darkColor = GameText.darkSignColor(sign);
        int color = darkColor;
        int light = state.lightCoords;
        int outline = 0;
        if (sign.hasGlowingText()) {
            color = GameText.glowingSignColor(sign);
            light = 15728880;
            if (sign.getColor() == DyeColor.BLACK || state.drawOutline) {
                outline = darkColor;
            }
        }
        layout.get().submit(pose, collector, light, color, outline);
        callback.cancel();
    }
}
