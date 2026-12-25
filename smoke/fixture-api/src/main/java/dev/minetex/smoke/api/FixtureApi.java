package dev.minetex.smoke.api;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.FormattedText;

/** Client calls used by the fixtures whose signatures changed in Minecraft 26.4. */
public final class FixtureApi {
    private FixtureApi() {}

    public static KeyEvent key(int key, int keycode, int modifiers) { return new KeyEvent(key, keycode, modifiers); }

    public static boolean isVisible(AbstractWidget widget) { return widget.visible; }

    /** Extracts a screen and its tooltips; the graphics object already knows the pointer position. */
    public static void extract(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        screen.extractRenderState(graphics, mouseX, mouseY, 0);
        graphics.extractDeferredElements(mouseX, mouseY, 0);
    }

    public static String string(FormattedText text) { return text.getString(); }
}
