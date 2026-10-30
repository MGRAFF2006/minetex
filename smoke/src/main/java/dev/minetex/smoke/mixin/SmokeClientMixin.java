package dev.minetex.smoke.mixin;

import dev.minetex.smoke.SmokeHarness;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class SmokeClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void minetexSmoke$start(CallbackInfo callback) {
        SmokeHarness.tick((Minecraft) (Object) this);
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void minetexSmoke$frame(boolean advance, CallbackInfo callback) {
        SmokeHarness.frame((Minecraft) (Object) this);
    }
}
