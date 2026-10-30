package dev.minetex.inlinesmoke.mixin;

import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiTextRenderState.class)
public interface TextStateAccessor {
    @Accessor("text")
    FormattedCharSequence minetexInlineSmoke$text();
}
