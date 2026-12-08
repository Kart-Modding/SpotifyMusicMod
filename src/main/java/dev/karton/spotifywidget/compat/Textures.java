package dev.karton.spotifywidget.compat;

import com.mojang.blaze3d.platform.NativeImage;
import dev.karton.spotifywidget.SpotifyWidgetClient;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
//? if >=26.4 {
/*import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
*///?} else
import net.minecraft.client.renderer.texture.DynamicTexture;

/** Turns decoded ARGB pixels into a registered game texture. Render thread only. */
public final class Textures {
    //? if >=26.4 {
    /*// 26.4 external textures are not closed by the TextureManager, so we own their GPU resources
    private static final Map<Identifier, TextureResources> UPLOADED = new HashMap<>();
    *///?}

    private Textures() {
    }

    public static Identifier upload(String name, int[] argb, int size) {
        return upload(name, argb, size, size);
    }

    public static Identifier upload(String name, int[] argb, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) return null;
        try {
            NativeImage image = new NativeImage(width, height, false);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int color = argb[y * width + x];
                    //? if >=1.21.2 {
                    image.setPixel(x, y, color);
                    //?} else
                    /*image.setPixelRGBA(x, y, toAbgr(color));*/
                }
            }
            Identifier id = Identifier.fromNamespaceAndPath(SpotifyWidgetClient.MOD_ID, name);
            //? if >=26.4 {
            /*TextureResources texture;
            try (image) {
                texture = TextureResources.from2dImage(() -> name, image);
            }
            release(id);
            minecraft.getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
            UPLOADED.put(id, texture);
            *///?} else {
            //? if >=1.21.5 {
            DynamicTexture texture = new DynamicTexture(() -> name, image);
            //?} else
            /*DynamicTexture texture = new DynamicTexture(image);*/
            minecraft.getTextureManager().register(id, texture);
            //?}
            return id;
        } catch (Exception e) {
            SpotifyWidgetClient.LOGGER.warn("Could not upload album art texture", e);
            return null;
        }
    }

    public static void release(Identifier id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft != null) minecraft.getTextureManager().release(id);
        //? if >=26.4 {
        /*TextureResources texture = UPLOADED.remove(id);
        if (texture != null) texture.close();
        *///?}
    }

    /** Pre-1.21.2 NativeImage stores pixels as ABGR. */
    private static int toAbgr(int argb) {
        return (argb & 0xFF00FF00)
                | ((argb >> 16) & 0xFF)
                | ((argb & 0xFF) << 16);
    }
}
