package dev.minetex.signsmoke.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import org.spongepowered.asm.mixin.Mixin;

/** Rows are public edit boxes since 26.4, so no field access is needed. */
@Mixin(AbstractSignEditScreen.class)
public interface SignEditFieldAccessor {}
