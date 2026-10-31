package dev.minetex.signsmoke.mixin;

import dev.minetex.signsmoke.SignSmokeHarness;
import dev.minetex.signsmoke.SignSubmitTrace;
import dev.minetex.signsmoke.SignLifetimeSmokeHarness;
import dev.minetex.signsmoke.SignInteractionSmokeHarness;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class SignSmokeClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void minetexSignSmoke$tick(CallbackInfo callback) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (SignLifetimeSmokeHarness.enabled()) { SignLifetimeSmokeHarness.tick(minecraft); }
        else if (SignInteractionSmokeHarness.enabled()) { SignInteractionSmokeHarness.tick(minecraft); }
        else { SignSmokeHarness.tick(minecraft); }
    }

    @Inject(method = "renderFrame", at = @At("HEAD"))
    private void minetexSignSmoke$beginFrame(boolean advance, CallbackInfo callback) {
        SignSmokeHarness.beginFrame();
        if (SignLifetimeSmokeHarness.enabled()) { SignLifetimeSmokeHarness.beginFrame(); }
        else { SignSubmitTrace.beginFrame(); }
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;endFrame()V", shift = At.Shift.AFTER))
    private void minetexSignSmoke$completedWorldFrame(boolean advance, CallbackInfo callback) {
        SignSmokeHarness.completedWorldFrame();
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void minetexSignSmoke$frame(boolean advance, CallbackInfo callback) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (SignLifetimeSmokeHarness.enabled()) { SignLifetimeSmokeHarness.frame(minecraft); }
        else if (SignInteractionSmokeHarness.enabled()) { SignInteractionSmokeHarness.frame(minecraft); }
        else { SignSmokeHarness.frame(minecraft); }
    }
}
