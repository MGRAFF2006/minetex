package dev.minetex.smoke;

import net.minecraft.client.Minecraft;

/** Per-client completion signal for versions without Minecraft's readiness getter. */
public interface SmokeStartup {
    boolean minetexSmoke$isGameLoadFinished();

    static boolean isReady(Minecraft minecraft) {
        return ((SmokeStartup) (Object) minecraft).minetexSmoke$isGameLoadFinished();
    }
}
