package dev.minetex.signsmoke.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuSampler;
import dev.minetex.signsmoke.SignLifetimeSmokeHarness;
import dev.minetex.signsmoke.SignSubmitTrace;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pixels are freed after the upload, so inspect them while vanilla creates the texture. */
@Mixin(TextureResources.class)
abstract class SignTextureTraceMixin {
    @Inject(method = "from2dImage(Ljava/util/function/Supplier;Lcom/mojang/blaze3d/platform/NativeImage;Lcom/mojang/renderpearl/api/textures/GpuSampler;)Lnet/minecraft/client/renderer/texture/TextureResources;",
            at = @At("RETURN"))
    private static void minetexSignSmoke$uploaded(Supplier<String> label, NativeImage pixels, GpuSampler sampler,
            CallbackInfoReturnable<TextureResources> callback) {
        if (!SignLifetimeSmokeHarness.enabled() && label.get().startsWith("minetex:")) {
            SignSubmitTrace.uploaded(Identifier.parse(label.get()), pixels, callback.getReturnValue().textureView());
        }
    }
}
