package dev.minetex.signsmoke.mixin;

import dev.minetex.signsmoke.SignLifetimeSmokeHarness;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class, LevelRenderer.class, TextureManager.class})
abstract class SignLifetimeShutdownMixin {
    @Inject(method = "close", at = @At("HEAD"))
    private void minetexSignLifetime$textureShutdown(CallbackInfo callback) {
        if ((Object) this instanceof TextureManager) {
            // Minecraft's production injection precedes this native call; it must have released signs.
            SignLifetimeSmokeHarness.textureShutdown();
        }
    }

    @Inject(method = "close", at = @At("RETURN"))
    private void minetexSignLifetime$rendererClosed(CallbackInfo callback) {
        if ((Object) this instanceof GameRenderer) { SignLifetimeSmokeHarness.rendererClosed(true); }
        if ((Object) this instanceof LevelRenderer) { SignLifetimeSmokeHarness.rendererClosed(false); }
    }
}
