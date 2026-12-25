package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class BookLifecycleMixin {
    @Unique private int minetex$bookRenderDepth;

    @Inject(method = "renderFrame", at = @At("HEAD"))
    private void minetex$beginBookFrame(boolean advance, CallbackInfo callback) {
        minetex$bookRenderDepth++;
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void minetex$releaseCompletedBookFrames(boolean advance, CallbackInfo callback) {
        // setScreenAndShow can render recursively. An outer frame can still own old views.
        if (--minetex$bookRenderDepth == 0) {
            FormulaGlyphs.releaseRetiredBooks();
        }
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("RETURN"))
    private void minetex$disconnectBooks(Screen screen, boolean keepPacks, boolean stopSound, CallbackInfo callback) {
        FormulaGlyphs.clearBooks();
    }

    @Inject(method = "clearClientLevel", at = @At("RETURN"))
    private void minetex$clearWorldBooks(Screen screen, CallbackInfo callback) {
        FormulaGlyphs.clearBooks();
    }

    @Inject(method = "close", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;close()V"))
    private void minetex$shutdownBooks(CallbackInfo callback) {
        // Since 26.4 the texture manager no longer frees textures it did not create.
        FormulaGlyphs.clear();
        FormulaGlyphs.clearBooks();
        FormulaGlyphs.releaseRetiredBooks();
    }
}
