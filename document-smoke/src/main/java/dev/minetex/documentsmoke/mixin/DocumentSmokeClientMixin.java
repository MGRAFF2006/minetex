package dev.minetex.documentsmoke.mixin;

import dev.minetex.documentsmoke.DocumentSmokeHarness;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class DocumentSmokeClientMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void minetexDocuments$start(CallbackInfo callback) {
        DocumentSmokeHarness.tick((Minecraft) (Object) this);
    }

    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void minetexDocuments$frame(boolean advance, CallbackInfo callback) {
        DocumentSmokeHarness.frame((Minecraft) (Object) this);
    }
}
