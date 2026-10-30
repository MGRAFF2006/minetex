package dev.minetex.smoke;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Uses Minecraft's actual chat extractor and font renderer without joining a world. */
final class SmokeScreen extends Screen {
    SmokeScreen() {
        super(Component.literal("MineTeX client smoke test"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xff17232d);
        graphics.text(font, "MineTeX / Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().id(), 12, 12, 0xffe6f2e5);
        graphics.text(font, "Real chat rendering: formulas, wrapping, styles and raw fallback", 12, 28, 0xffa9b8c6);
        SmokePlatform.chat(minecraft).extractRenderState(graphics, font,
                SmokePlatform.guiTicks(minecraft), mouseX, mouseY,
                ChatComponent.DisplayMode.FOREGROUND, false);
        graphics.text(font, "Client-only smoke fixture / no world or server", 12, height - 20, 0xffa9b8c6);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
