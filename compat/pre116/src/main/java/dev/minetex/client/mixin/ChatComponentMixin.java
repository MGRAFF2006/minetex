package dev.minetex.client.mixin;

import dev.minetex.client.FormulaGlyphs;
import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
abstract class ChatComponentMixin {
    @Shadow @Final private List<GuiMessage> allMessages;
    @Shadow @Final private List<GuiMessage> trimmedMessages;
    @Shadow private int chatScrollbarPos;
    @Shadow private boolean newMessageSinceScroll;
    @Shadow public abstract void rescaleChat();
    @Shadow public abstract int getLinesPerPage();
    @Unique private int minetex$addDepth;
    @Unique private boolean minetex$pendingReflow;
    @Unique private boolean minetex$reflowing;

    // Every font read in this class serves chat drawing, wrapping or mouse hit testing.
    @Redirect(method = "*", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/Minecraft;font:Lnet/minecraft/client/gui/Font;"))
    private Font minetex$chatFont(Minecraft minecraft) {
        return FormulaGlyphs.font(minecraft.font);
    }

    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;IIZ)V", at = @At("HEAD"))
    private void minetex$reserveLiteralCharacters(Component text, int id, int tick, boolean displayOnly,
            CallbackInfo callback) {
        minetex$addDepth++;
        if (FormulaGlyphs.reserve(text)) {
            minetex$pendingReflow = true;
        }
    }

    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;IIZ)V", at = @At("RETURN"))
    private void minetex$reflowCollidingCharacters(Component text, int id, int tick, boolean displayOnly,
            CallbackInfo callback) {
        minetex$addDepth--;
        if (minetex$addDepth == 0 && minetex$pendingReflow && !minetex$reflowing) {
            minetex$reflow();
        }
    }

    @Inject(method = "rescaleChat", at = @At("HEAD"))
    private void minetex$reserveHistoryBeforeReflow(CallbackInfo callback) {
        // Reserve the entire translated history before the first equation can take a code point.
        for (GuiMessage message : allMessages) {
            FormulaGlyphs.reserve(message.getMessage());
        }
        minetex$pendingReflow = false;
        FormulaGlyphs.takeReload();
    }

    @Inject(method = "render(I)V", at = @At("HEAD"))
    private void minetex$refreshBeforeDrawing(CallbackInfo callback) {
        minetex$refreshAfterReload();
    }

    @Inject(method = "getClickedComponentAt", at = @At("HEAD"))
    private void minetex$refreshBeforeHitTesting(CallbackInfoReturnable<Component> callback) {
        minetex$refreshAfterReload();
    }

    @Unique
    private void minetex$refreshAfterReload() {
        if (!minetex$reflowing && FormulaGlyphs.takeReload()) {
            minetex$reflow();
        }
    }

    @Unique
    private void minetex$reflow() {
        int scroll = chatScrollbarPos;
        boolean unread = newMessageSinceScroll;
        minetex$reflowing = true;
        try {
            rescaleChat();
        } finally {
            minetex$reflowing = false;
        }
        chatScrollbarPos = Math.min(scroll, Math.max(0, trimmedMessages.size() - getLinesPerPage()));
        newMessageSinceScroll = unread;
    }

    // Official bytecode has three row-height constants in render, one in hit testing and one in pagination.
    @ModifyConstant(method = {"render(I)V", "getClickedComponentAt", "getLinesPerPage"},
            constant = @Constant(intValue = 9), require = 5)
    private int minetex$equationRows(int height) {
        return FormulaGlyphs.hasFormulas() ? 18 : height;
    }

    @ModifyConstant(method = "getClickedComponentAt", constant = @Constant(doubleValue = 9.0))
    private double minetex$equationHitRows(double height) {
        return FormulaGlyphs.hasFormulas() ? 18.0 : height;
    }

    @ModifyArg(method = "render(I)V", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/Font;drawShadow(Ljava/lang/String;FFI)I"), index = 2)
    private float minetex$equationBaseline(float y) {
        return FormulaGlyphs.hasFormulas() ? y - 4 : y;
    }

    @Inject(method = "clearMessages", at = @At("RETURN"))
    private void minetex$clearFormulaTextures(boolean clearHistory, CallbackInfo callback) {
        FormulaGlyphs.clear();
        minetex$pendingReflow = false;
    }
}
