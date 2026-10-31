package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(GameRenderer.class)
abstract class SignWorldRenderMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel()V"))
    private void minetex$guardNormalSignWorld(GameRenderer renderer) {
        FormulaGlyphs.signFrames().renderWorld(renderer::renderLevel);
    }
}
