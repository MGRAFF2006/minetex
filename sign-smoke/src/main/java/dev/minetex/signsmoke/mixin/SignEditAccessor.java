package dev.minetex.signsmoke.mixin;

import net.minecraft.client.gui.font.TextFieldHelper;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.world.level.block.entity.SignTextSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractSignEditScreen.class)
public interface SignEditAccessor {
    @Accessor("messages") String[] minetexSignInteraction$messages();
    @Accessor("signField") TextFieldHelper minetexSignInteraction$field();
    @Accessor("line") int minetexSignInteraction$line();
    @Accessor("slot") SignTextSlot minetexSignInteraction$slot();
}
