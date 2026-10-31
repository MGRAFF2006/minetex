package dev.minetex.signsmoke.mixin;

import dev.minetex.signsmoke.SignSubmitTrace;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureManager.class)
abstract class SignTextureTraceMixin {
    @Inject(method = "register(Lnet/minecraft/resources/Identifier;Lnet/minecraft/client/renderer/texture/AbstractTexture;)V", at = @At("RETURN"))
    private void minetexSignSmoke$uploaded(Identifier id, AbstractTexture texture, CallbackInfo callback) {
        SignSubmitTrace.uploaded(id, texture);
    }
}
