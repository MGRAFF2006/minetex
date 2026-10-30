package dev.minetex.inlinesmoke.mixin;

import java.util.List;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BookEditScreen.class)
public interface BookEditAccessor {
    @Accessor("pages")
    List<String> minetexInlineSmoke$pages();

    @Accessor("page")
    MultiLineEditBox minetexInlineSmoke$editor();
}
