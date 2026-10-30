package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Font.class)
abstract class FontMixin {
    @Shadow @Final private Function<ResourceLocation, FontSet> fonts;

    @Inject(method = "getFontSet", at = @At("HEAD"), cancellable = true)
    private void minetex$formulaFont(ResourceLocation font, CallbackInfoReturnable<FontSet> callback) {
        if (!font.getNamespace().equals("minetex")) {
            return;
        }
        FontSet source = FormulaGlyphs.source(font, fonts.apply(Style.DEFAULT_FONT));
        if (source != null) {
            callback.setReturnValue(source);
        }
    }
}
