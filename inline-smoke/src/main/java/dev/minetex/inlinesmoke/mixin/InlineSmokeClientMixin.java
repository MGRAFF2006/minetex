package dev.minetex.inlinesmoke.mixin;

import dev.minetex.inlinesmoke.InlineBookSmokeHarness;
import dev.minetex.inlinesmoke.TextureCacheSmokeHarness;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class InlineSmokeClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void minetexInlineSmoke$tick(CallbackInfo callback) {
        if (TextureCacheSmokeHarness.enabled()) {
            TextureCacheSmokeHarness.tick((Minecraft) (Object) this);
        } else {
            InlineBookSmokeHarness.tick((Minecraft) (Object) this);
        }
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void minetexInlineSmoke$frame(boolean advance, CallbackInfo callback) {
        if (TextureCacheSmokeHarness.enabled()) {
            TextureCacheSmokeHarness.frame((Minecraft) (Object) this);
        } else {
            InlineBookSmokeHarness.frame((Minecraft) (Object) this);
        }
    }
}
