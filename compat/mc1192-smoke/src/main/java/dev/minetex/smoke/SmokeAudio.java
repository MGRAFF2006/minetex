package dev.minetex.smoke;

import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;

/** The earlier options API exposes a direct volume setter. */
final class SmokeAudio {
    private SmokeAudio() {}

    static void mute(Minecraft minecraft) {
        minecraft.options.setSoundCategoryVolume(SoundSource.MASTER, 0.0F);
    }
}
