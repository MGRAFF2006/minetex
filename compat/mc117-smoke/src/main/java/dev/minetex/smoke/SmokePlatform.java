package dev.minetex.smoke;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Consumer;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** Minecraft 1.17 capture uses the render target texture dimensions. */
final class SmokePlatform {
    private SmokePlatform() {}

    static ClickEvent suggestCommand(String command) {
        return new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command);
    }

    static HoverEvent showText(Component text) {
        return new HoverEvent(HoverEvent.Action.SHOW_TEXT, text);
    }

    static void takeScreenshot(RenderTarget target, Consumer<NativeImage> consumer) {
        // Match the newer callback contract: the consumer owns and closes the image.
        consumer.accept(Screenshot.takeScreenshot(target.width, target.height, target));
    }
}
