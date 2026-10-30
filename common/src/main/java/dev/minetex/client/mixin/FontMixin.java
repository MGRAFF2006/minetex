package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.network.chat.FontDescription;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Font.class)
abstract class FontMixin {
    @Inject(method = "getGlyphSource", at = @At("HEAD"), cancellable = true)
    private void minetex$formulaFont(FontDescription font, CallbackInfoReturnable<GlyphSource> callback) {
        if (!(font instanceof FontDescription.Resource resource)
                || !resource.id().getNamespace().equals("minetex")) {
            return;
        }
        GlyphSource source = FormulaGlyphs.source(font);
        if (source != null) {
            callback.setReturnValue(source);
        }
    }
}
