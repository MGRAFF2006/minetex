package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.gui.font.FontSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FontSet.class)
abstract class FontReloadMixin {
    @Inject(method = "reload", at = @At("RETURN"))
    private void minetex$reloadFormulaTextures(CallbackInfo callback) {
        FormulaGlyphs.reload();
    }
}
