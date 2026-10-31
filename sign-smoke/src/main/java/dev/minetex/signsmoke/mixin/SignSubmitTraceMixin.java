package dev.minetex.signsmoke.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minetex.signsmoke.SignSubmitTrace;
import dev.minetex.signsmoke.SignLifetimeSmokeHarness;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SubmitNodeCollection.class)
abstract class SignSubmitTraceMixin {
    @Inject(method = "submitText", at = @At("HEAD"))
    private void minetexSignSmoke$submitted(PoseStack pose, float x, float y, FormattedCharSequence text,
            boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline,
            CallbackInfo callback) {
        if (!SignLifetimeSmokeHarness.enabled()) {
            SignSubmitTrace.submitted(pose, x, y, text, shadow, mode, light, color, background, outline);
        }
    }
}
