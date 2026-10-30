package dev.minetex.smoke;

import net.minecraft.client.Minecraft;

/** Native completion getter for newer smoke targets. */
public final class SmokeStartup {
    private SmokeStartup() {}

    public static boolean isReady(Minecraft minecraft) {
        return minecraft.isGameLoadFinished();
    }
}
