package dev.minetex.document.client.mixin;

import dev.minetex.document.client.DocumentLibraryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class DocumentScreenMixin {
    @Shadow protected abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget);

    @Unique private Button minetexDocuments$button;

    @Inject(method = {"init(II)V", "resize(II)V"}, at = @At("RETURN"))
    private void minetexDocuments$entry(int width, int height, CallbackInfo callback) {
        minetexDocuments$addEntry();
    }

    @Inject(method = "rebuildWidgets", at = @At("RETURN"))
    private void minetexDocuments$rebuilt(CallbackInfo callback) {
        minetexDocuments$addEntry();
    }

    @Unique
    private void minetexDocuments$addEntry() {
        Screen screen = (Screen) (Object) this;
        if (screen instanceof TitleScreen || screen instanceof PauseScreen || screen instanceof BookViewScreen) {
            if (screen.children().contains(minetexDocuments$button)) { return; }
            minetexDocuments$button = addRenderableWidget(Button.builder(Component.literal("MineTeX documents"), button ->
                    Minecraft.getInstance().setScreenAndShow(new DocumentLibraryScreen(screen)))
                    .bounds(8, 8, Math.min(122, screen.width - 16), 20).build());
        }
    }
}
