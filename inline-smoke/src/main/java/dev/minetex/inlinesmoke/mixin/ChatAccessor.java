package dev.minetex.inlinesmoke.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ChatComponent.class)
public interface ChatAccessor {
    @Invoker("extractRenderState")
    void minetexInlineSmoke$extract(ChatComponent.ChatGraphicsAccess graphics, int screenHeight,
            int ticks, ChatComponent.DisplayMode displayMode);
}
