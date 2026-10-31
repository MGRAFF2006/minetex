package dev.minetex.smoke;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Uses Minecraft's PoseStack GUI API before GuiGraphics. */
final class SmokeScreen extends Screen {
    SmokeScreen() {
        super(Component.literal("MineTeX client smoke test"));
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        GuiComponent.fill(pose, 0, 0, width, height, 0xff17232d);
        GuiComponent.drawString(pose, font, "MineTeX / Minecraft " + SmokeFont.version(), 12, 12, 0xffe6f2e5);
        GuiComponent.drawString(pose, font, "Real chat rendering: formulas, wrapping, styles and raw fallback", 12, 28, 0xffa9b8c6);
        // Mirror this version's native Gui.render caller context.
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        pose.pushPose();
        pose.translate(0, height - 48, 0);
        SmokeHarness.beginChatFrame();
        minecraft.gui.getChat().render(pose, minecraft.gui.getGuiTicks());
        SmokeHarness.endChatFrame();
        pose.popPose();
        GuiComponent.drawString(pose, font, "Client-only smoke fixture / no world or server", 12, height - 20, 0xffa9b8c6);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
