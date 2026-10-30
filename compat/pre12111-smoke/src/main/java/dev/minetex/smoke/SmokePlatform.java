package dev.minetex.smoke;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Consumer;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** Current event and asynchronous screenshot APIs used by the shared fixture. */
final class SmokePlatform {
    private SmokePlatform() {}

    static ClickEvent suggestCommand(String command) {
        return new ClickEvent.SuggestCommand(command);
    }

    static HoverEvent showText(Component text) {
        return new HoverEvent.ShowText(text);
    }

    static void takeScreenshot(RenderTarget target, Consumer<NativeImage> consumer) {
        Screenshot.takeScreenshot(target, consumer);
    }
}
