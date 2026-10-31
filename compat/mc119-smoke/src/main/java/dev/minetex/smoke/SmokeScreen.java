package dev.minetex.smoke;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;

/** Uses Minecraft's PoseStack GUI API before GuiGraphics. */
final class SmokeScreen extends ChatScreen {
    SmokeScreen() {
        super("");
    }

    // Keep native ChatScreen focus while omitting its server-backed editor/preview lifecycle.
    @Override
    protected void init() {}

    @Override
    public void tick() {}

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        init(minecraft, width, height);
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getTitle());
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        GuiComponent.fill(pose, 0, 0, width, height, 0xff17232d);
        GuiComponent.drawString(pose, font, "MineTeX / Minecraft " + SmokeFont.version(), 12, 12, 0xffe6f2e5);
        GuiComponent.drawString(pose, font, "Real chat rendering: formulas, wrapping, styles and raw fallback", 12, 28, 0xffa9b8c6);
        SmokePagination.check(minecraft);
        // Mirror this version's native Gui.render caller context.
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        pose.pushPose();
        pose.translate(0, height - 48, 0);
        SmokeStyleLookup.beginFrame();
        SmokeHarness.beginChatFrame();
        minecraft.gui.getChat().render(pose, minecraft.gui.getGuiTicks());
        SmokeHarness.endChatFrame();
        SmokeStyleLookup.endFrame(minecraft);
        pose.popPose();
        GuiComponent.drawString(pose, font, "Client-only smoke fixture / no world or server", 12, height - 20, 0xffa9b8c6);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
