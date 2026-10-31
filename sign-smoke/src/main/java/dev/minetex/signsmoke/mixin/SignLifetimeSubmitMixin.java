package dev.minetex.signsmoke.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minetex.signsmoke.SignLifetimeSmokeHarness;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SubmitNodeCollection.class)
abstract class SignLifetimeSubmitMixin {
    @Inject(method = "submitText", at = @At("RETURN"))
    private void minetexSignLifetime$queued(PoseStack pose, float x, float y, FormattedCharSequence text,
            boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline,
            CallbackInfo callback) {
        // RETURN is essential: the native collection already owns the unprepared FCS here.
        SignLifetimeSmokeHarness.queued(text);
    }
}
