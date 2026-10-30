package dev.minetex.smoke.mixin;

import dev.minetex.smoke.SmokeStartup;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class StartupMixin implements SmokeStartup {
    @Unique
    private boolean minetexSmoke$gameLoadFinished;

    @Inject(method = "onGameLoadFinished()V", at = @At("RETURN"))
    private void minetexSmoke$loaded(CallbackInfo callback) {
        minetexSmoke$gameLoadFinished = true;
    }

    @Override
    public boolean minetexSmoke$isGameLoadFinished() {
        return minetexSmoke$gameLoadFinished;
    }
}
