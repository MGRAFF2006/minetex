package dev.minetex.inlinesmoke.mixin;

import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BookViewScreen.class)
public interface BookViewAccessor {
    @Invoker("visitText")
    void minetexInlineSmoke$visit(ActiveTextCollector collector, boolean clickableOnly);

    @Accessor("currentPage")
    int minetexInlineSmoke$page();

    @Accessor("bookAccess")
    BookViewScreen.BookAccess minetexInlineSmoke$book();

    @Accessor("forwardButton")
    PageButton minetexInlineSmoke$forward();

    @Accessor("backButton")
    PageButton minetexInlineSmoke$back();
}
