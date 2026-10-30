package dev.minetex.smoke;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Uses Minecraft's actual chat extractor and font renderer without joining a world. */
final class SmokeScreen extends Screen {
    SmokeScreen() {
        super(Component.literal("MineTeX client smoke test"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xff17232d);
        graphics.drawString(font, "MineTeX / Minecraft " + SmokeFont.version(), 12, 12, 0xffe6f2e5);
        graphics.drawString(font, "Real chat rendering: formulas, wrapping, styles and raw fallback", 12, 28, 0xffa9b8c6);
        SmokeHarness.beginChatFrame();
        minecraft.gui.getChat().render(graphics, minecraft.gui.getGuiTicks(), mouseX, mouseY, true);
        SmokeHarness.endChatFrame();
        graphics.drawString(font, "Client-only smoke fixture / no world or server", 12, height - 20, 0xffa9b8c6);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
