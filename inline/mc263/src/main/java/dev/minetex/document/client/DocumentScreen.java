package dev.minetex.document.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Draws document content below its widgets. Minecraft 26.4 changed the vanilla draw signature. */
abstract class DocumentScreen extends Screen {
    protected DocumentScreen(Component title) { super(title); }

    protected abstract void drawDocument(GuiGraphicsExtractor graphics);

    @Override
    public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawDocument(graphics);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }
}
