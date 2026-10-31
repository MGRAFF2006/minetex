package dev.minetex.smoke;

import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;

/** Direct access to the eight native settings used by this fixture. */
final class SmokeOptions {
    private SmokeOptions() {}

    static void narrator(Minecraft minecraft, NarratorStatus value) {
        minecraft.options.narrator().set(value);
    }

    static void guiScale(Minecraft minecraft, int value) {
        minecraft.options.guiScale().set(value);
    }

    static void chatWidth(Minecraft minecraft, double value) {
        minecraft.options.chatWidth().set(value);
    }

    static void chatScale(Minecraft minecraft, double value) {
        minecraft.options.chatScale().set(value);
    }

    static void chatHeightUnfocused(Minecraft minecraft, double value) {
        minecraft.options.chatHeightUnfocused().set(value);
    }

    static void chatOpacity(Minecraft minecraft, double value) {
        minecraft.options.chatOpacity().set(value);
    }

    static void chatLineSpacing(Minecraft minecraft, double value) {
        minecraft.options.chatLineSpacing().set(value);
    }

    static void textBackgroundOpacity(Minecraft minecraft, double value) {
        minecraft.options.textBackgroundOpacity().set(value);
    }
}
