package dev.minetex.inlinesmoke.mixin;

import dev.minetex.inlinesmoke.InlineBookSmokeHarness;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class InlineSmokeClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void minetexInlineSmoke$tick(CallbackInfo callback) {
        InlineBookSmokeHarness.tick((Minecraft) (Object) this);
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void minetexInlineSmoke$frame(boolean advance, CallbackInfo callback) {
        InlineBookSmokeHarness.frame((Minecraft) (Object) this);
    }
}
