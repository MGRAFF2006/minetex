package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class SignLifecycleMixin {
    @Shadow public ClientLevel level;

    @Inject(method = "renderFrame", at = @At("HEAD"))
    private void minetex$beginSignFrame(boolean advance, CallbackInfo callback) {
        FormulaGlyphs.signFrames().beginFrame();
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;endFrame()V", shift = At.Shift.AFTER))
    private void minetex$completedSignFrame(boolean advance, CallbackInfo callback) {
        FormulaGlyphs.signFrames().completedFrame();
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void minetex$endSignFrame(boolean advance, CallbackInfo callback) {
        // An exceptional missing RETURN intentionally leaves accounting fail-closed.
        if (FormulaGlyphs.signFrames().endFrame()) {
            FormulaGlyphs.releaseRetiredSigns();
        }
    }

    @Redirect(method = "grabPanoramixScreenshot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel()V"))
    private void minetex$guardDirectSignWorld(GameRenderer renderer) {
        FormulaGlyphs.signFrames().renderWorld(renderer::renderLevel);
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V", at = @At("HEAD"))
    private void minetex$disconnectSigns(Screen screen, boolean keepPacks, boolean stopSound, CallbackInfo callback) {
        FormulaGlyphs.retireSigns();
    }

    @Inject(method = "clearClientLevel", at = @At("HEAD"))
    private void minetex$clearWorldSigns(Screen screen, CallbackInfo callback) {
        FormulaGlyphs.retireSigns();
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void minetex$retireReplacedSigns(ClientLevel next, CallbackInfo callback) {
        if (level != next) {
            FormulaGlyphs.retireSigns();
        }
    }

    @Inject(method = "setLevel", at = @At("RETURN"))
    private void minetex$installedSignWorld(ClientLevel next, CallbackInfo callback) {
        if (next != null) {
            FormulaGlyphs.beginSigns();
        }
    }

    @Inject(method = "close", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;close()V"))
    private void minetex$shutdownSigns(CallbackInfo callback) {
        // Native GameRenderer.close and LevelRenderer.close have both completed here.
        FormulaGlyphs.shutdownSigns();
    }
}
