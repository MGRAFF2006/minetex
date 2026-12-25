package dev.minetex.smoke;

import com.mojang.blaze3d.pipeline.RenderTarget;
import dev.minetex.smoke.mixin.ChatAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** Version-specific client access; the assertions stay shared. */
final class SmokePlatform {
    static Screen screen(Minecraft minecraft) {
        return minecraft.gui.screen();
    }

    static boolean hasOverlay(Minecraft minecraft) {
        return minecraft.gui.overlay() != null;
    }

    static ChatComponent chat(Minecraft minecraft) {
        return minecraft.gui.hud.getChat();
    }

    static int guiTicks(Minecraft minecraft) {
        return minecraft.gui.hud.getGuiTicks();
    }

    static RenderTarget renderTarget(Minecraft minecraft) {
        return minecraft.gameRenderer.mainRenderTarget();
    }

    static void extractChat(Minecraft minecraft, ChatComponent.ChatGraphicsAccess graphics) {
        ((ChatAccessor) chat(minecraft)).minetexSmoke$extract(graphics,
                minecraft.getWindow().getGuiScaledHeight(), guiTicks(minecraft),
                ChatComponent.DisplayMode.FOREGROUND);
    }

    static boolean isUploaded(Minecraft minecraft, Identifier id) {
        // An unregistered ID resolves to a fallback texture, so check whose storage this is.
        return minecraft.getTextureManager().getTexture(id) instanceof TextureResources texture
                && texture.texture().getLabel().equals(id.toString());
    }
}
