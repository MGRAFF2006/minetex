package dev.minetex.smoke;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

final class SmokeAudio {
    private SmokeAudio() {}

    static void mute(Minecraft minecraft) {
        minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
    }
}
