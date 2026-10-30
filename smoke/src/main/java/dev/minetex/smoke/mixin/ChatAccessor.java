package dev.minetex.smoke.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChatComponent.class)
public interface ChatAccessor {
    @Accessor("allMessages")
    List<GuiMessage> minetexSmoke$messages();

    @Accessor("trimmedMessages")
    List<GuiMessage.Line> minetexSmoke$lines();

    @Invoker("extractRenderState")
    void minetexSmoke$extract(ChatComponent.ChatGraphicsAccess graphics, int screenHeight,
            int ticks, ChatComponent.DisplayMode displayMode);
}
