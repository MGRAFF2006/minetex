package dev.minetex.smoke.mixin;

import dev.minetex.smoke.SmokeHarness;
import dev.minetex.smoke.production.ProductionProbe;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class SmokeClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void minetexSmoke$start(CallbackInfo callback) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (ProductionProbe.verify(minecraft)) {
            // The shared harness still requires the natural TitleScreen and rejects loader errors.
            SmokeHarness.tick(minecraft);
        }
    }

    @Inject(method = "runTick", at = @At("RETURN"))
    private void minetexSmoke$frame(boolean advance, CallbackInfo callback) {
        SmokeHarness.frame((Minecraft) (Object) this);
    }
}
