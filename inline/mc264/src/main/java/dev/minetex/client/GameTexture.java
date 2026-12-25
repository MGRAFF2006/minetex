package dev.minetex.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** A registered texture that owns its GPU storage: the manager never closes external textures. */
public final class GameTexture implements AutoCloseable {
    private final Identifier id;
    private final TextureResources texture;

    /** Takes ownership of the pixels and frees them after the upload. */
    public GameTexture(Identifier id, NativeImage pixels) {
        this.id = id;
        try (pixels) {
            texture = TextureResources.from2dImage(id::toString, pixels);
        }
        try {
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        } catch (RuntimeException | Error failure) {
            texture.close();
            throw failure;
        }
    }

    public Identifier id() { return id; }

    public GpuTextureView view() { return texture.textureView(); }

    @Override
    public void close() {
        Minecraft.getInstance().getTextureManager().release(id);
        texture.close();
    }
}
