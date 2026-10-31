package dev.minetex.smoke;

import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;

/** Direct access to the eight native settings used by this fixture. */
final class SmokeOptions {
    private SmokeOptions() {}

    static void narrator(Minecraft minecraft, NarratorStatus value) {
        minecraft.options.narratorStatus = value;
    }

    static void guiScale(Minecraft minecraft, int value) {
        minecraft.options.guiScale = value;
    }

    static void chatWidth(Minecraft minecraft, double value) {
        minecraft.options.chatWidth = value;
    }

    static void chatScale(Minecraft minecraft, double value) {
        minecraft.options.chatScale = value;
    }

    static void chatHeightUnfocused(Minecraft minecraft, double value) {
        minecraft.options.chatHeightUnfocused = value;
    }

    static void chatOpacity(Minecraft minecraft, double value) {
        minecraft.options.chatOpacity = value;
    }

    static void chatLineSpacing(Minecraft minecraft, double value) {
        minecraft.options.chatLineSpacing = value;
    }

    static void textBackgroundOpacity(Minecraft minecraft, double value) {
        minecraft.options.textBackgroundOpacity = value;
    }
}
