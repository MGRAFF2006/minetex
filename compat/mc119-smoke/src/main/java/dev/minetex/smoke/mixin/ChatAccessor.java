package dev.minetex.smoke.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import net.minecraft.network.chat.Component;

@Mixin(ChatComponent.class)
public interface ChatAccessor {
    @Accessor("allMessages")
    List<?> minetexSmoke$messages();

    @Accessor("trimmedMessages")
    List<?> minetexSmoke$lines();
    @Invoker("addMessage")
    void minetexSmoke$addMessage(Component content, int id);
}
