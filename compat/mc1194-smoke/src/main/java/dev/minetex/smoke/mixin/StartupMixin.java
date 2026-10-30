package dev.minetex.smoke.mixin;

import dev.minetex.smoke.SmokeStartup;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Minecraft.class)
abstract class StartupMixin implements SmokeStartup {
    @Unique
    private boolean minetexSmoke$initialReloadComplete;

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/screens/LoadingOverlay;<init>(Lnet/minecraft/client/Minecraft;Lnet/minecraft/server/packs/resources/ReloadInstance;Ljava/util/function/Consumer;Z)V"),
            index = 2, require = 1, allow = 1)
    private Consumer<Optional<Throwable>> minetexSmoke$observeInitialReload(
            Consumer<Optional<Throwable>> original) {
        return result -> {
            // Preserve the original callback's arguments, order and exception propagation.
            original.accept(result);
            if (result.isEmpty()) {
                minetexSmoke$initialReloadComplete = true;
            }
        };
    }

    @Override
    public boolean minetexSmoke$isGameLoadFinished() {
        return minetexSmoke$initialReloadComplete;
    }
}
