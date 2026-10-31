package dev.minetex.signsmoke.mixin;

import dev.minetex.signsmoke.SignLifetimeSmokeHarness;
import net.minecraft.client.gui.font.TextRenderable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.feature.TextFeatureRenderer$GlyphRenderer")
abstract class SignLifetimePreparedMixin {
    @Inject(method = "acceptRenderable", at = @At("RETURN"))
    private void minetexSignLifetime$nativeGlyph(TextRenderable renderable, CallbackInfo callback) {
        // The actual world feature renderer has now prepared its render type and emitted vertices.
        SignLifetimeSmokeHarness.prepared(renderable);
    }
}
