package dev.minetex.signsmoke.mixin;

import dev.minetex.signsmoke.SignInteractionSmokeHarness;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Test-only selection of both native filtering branches; no account properties are changed. */
@Mixin(Minecraft.class)
abstract class SignFilterOverrideMixin {
    @Inject(method = "isTextFilteringEnabled", at = @At("HEAD"), cancellable = true)
    private void minetexSignInteraction$filter(CallbackInfoReturnable<Boolean> callback) {
        Boolean override = SignInteractionSmokeHarness.filteringOverride();
        if (override != null) { callback.setReturnValue(override); }
    }
}
