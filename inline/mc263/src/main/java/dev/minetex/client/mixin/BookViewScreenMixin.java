package dev.minetex.client.mixin;

import dev.minetex.client.BookInlineLayout;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BookViewScreen.class)
abstract class BookViewScreenMixin extends Screen {
    @Shadow @Final private static Style PAGE_TEXT_STYLE;
    @Shadow private BookViewScreen.BookAccess bookAccess;
    @Shadow private int currentPage;

    protected BookViewScreenMixin(Component title) {
        super(title);
    }

    @Shadow
    private int backgroundLeft() {
        throw new AssertionError();
    }

    @Shadow
    private int backgroundTop() {
        throw new AssertionError();
    }

    @Shadow
    private Component getPageNumberMessage() {
        throw new AssertionError();
    }

    @Inject(method = "visitText(Lnet/minecraft/client/gui/ActiveTextCollector;Z)V", at = @At("HEAD"), cancellable = true)
    private void minetex$inlinePage(ActiveTextCollector collector, boolean clickableOnly, CallbackInfo callback) {
        FormattedText original = ComponentUtils.mergeStyles(bookAccess.getPage(currentPage), PAGE_TEXT_STYLE);
        var layout = BookInlineLayout.create(font, original);
        if (layout.isEmpty()) {
            return;
        }
        int left = backgroundLeft();
        int top = backgroundTop();
        if (!clickableOnly) {
            collector.accept(TextAlignment.RIGHT, left + 148, top + 16, getPageNumberMessage());
        }
        layout.get().visit(collector, left + 36, top + 30);
        callback.cancel();
    }
}
