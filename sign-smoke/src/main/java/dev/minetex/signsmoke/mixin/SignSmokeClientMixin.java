package dev.minetex.signsmoke.mixin;

import dev.minetex.signsmoke.SignSmokeHarness;
import dev.minetex.signsmoke.SignSubmitTrace;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class SignSmokeClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void minetexSignSmoke$tick(CallbackInfo callback) {
        SignSmokeHarness.tick((Minecraft) (Object) this);
    }

    @Inject(method = "renderFrame", at = @At("HEAD"))
    private void minetexSignSmoke$beginFrame(boolean advance, CallbackInfo callback) {
        SignSubmitTrace.beginFrame();
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void minetexSignSmoke$frame(boolean advance, CallbackInfo callback) {
        SignSmokeHarness.frame((Minecraft) (Object) this);
    }
}
