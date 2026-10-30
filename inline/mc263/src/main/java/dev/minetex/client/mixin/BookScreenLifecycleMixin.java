package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class BookScreenLifecycleMixin {
    @Shadow public abstract Screen screen();

    // The current screen is still the old screen here. This covers subclass overrides
    // of removed(), including lecterns, and returning from the PDF library starts fresh.
    @Inject(method = "setScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;removed()V", shift = At.Shift.AFTER))
    private void minetex$closeBookSession(Screen next, CallbackInfo callback) {
        if (screen() instanceof BookViewScreen) {
            FormulaGlyphs.clearBooks();
        }
    }
}
