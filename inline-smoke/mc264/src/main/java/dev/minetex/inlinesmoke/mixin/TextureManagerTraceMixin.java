package dev.minetex.inlinesmoke.mixin;

import dev.minetex.inlinesmoke.TextureCacheSmokeHarness;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureManager.class)
abstract class TextureManagerTraceMixin {
    @Inject(method = "registerProvider", at = @At("RETURN"))
    private void minetexInlineSmoke$textureKey(Identifier id, TextureProvider<?, ?> provider, CallbackInfo callback) {
        TextureCacheSmokeHarness.registered(id);
    }
}
