package dev.minetex.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** A registered texture that owns its GPU storage. Minecraft 26.4 replaced the API behind it. */
public final class GameTexture implements AutoCloseable {
    private final Identifier id;
    private final DynamicTexture texture;

    /** Takes ownership of the pixels, which the vanilla texture keeps until it is released. */
    public GameTexture(Identifier id, NativeImage pixels) {
        this.id = id;
        texture = new DynamicTexture(id::toString, pixels);
        Minecraft.getInstance().getTextureManager().register(id, texture);
    }

    public Identifier id() { return id; }

    public GpuTextureView view() { return texture.getTextureView(); }

    @Override
    public void close() { Minecraft.getInstance().getTextureManager().release(id); }
}
