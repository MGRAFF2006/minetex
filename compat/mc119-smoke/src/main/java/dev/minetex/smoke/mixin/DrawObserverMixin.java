package dev.minetex.smoke.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.minetex.smoke.SmokeHarness;
import dev.minetex.client.FormulaGlyphs;
import dev.minetex.smoke.SmokeViewport;
import dev.minetex.smoke.SmokeStyleLookup;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ChatComponent.class)
abstract class DrawObserverMixin {
    @Redirect(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;I)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;drawShadow(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/util/FormattedCharSequence;FFI)I"),
            require = 1, allow = 1)
    private int minetexSmoke$drawnRow(Font font, PoseStack pose, FormattedCharSequence text,
            float x, float y, int color) {
        // This exact chat call converts integer row coordinates to floats.
        if (x != (int) x || y != (int) y) {
            throw new IllegalStateException("Expected native chat row coordinates on the pixel grid");
        }
        OptionInstance<Double> option = Minecraft.getInstance().options.chatLineSpacing();
        double savedSpacing = option.get();
        if (savedSpacing != 0.0) {
            throw new IllegalStateException("Expected the controlled chat spacing option to remain zero");
        }
        ChatComponent chat = Minecraft.getInstance().gui.getChat();
        int expectedPage = chat.getHeight() / (FormulaGlyphs.hasFormulas() ? 18 : 9);
        if (chat.getLinesPerPage() != expectedPage) {
            throw new IllegalStateException("Chat pagination disagrees with the actual row spacing");
        }
        SmokeHarness.recordDraw(font, text, (int) x, (int) y, color, true);
        SmokeViewport.checkDraw(font, text, (int) x, (int) y, color, pose);
        SmokeStyleLookup.check(font, text, (int) x, (int) y, color, pose);
        int result = font.drawShadow(pose, text, x, y, color);
        if (option != Minecraft.getInstance().options.chatLineSpacing()
                || Double.compare(option.get(), savedSpacing) != 0) {
            throw new IllegalStateException("Rendering changed the saved chat spacing option");
        }
        return result;
    }
}
