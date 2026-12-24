package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.platform.NativeImage;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public final class Textures {
    private static final Map<String, DynamicTexture> LIVE = new HashMap<>();

    public static ResourceLocation id(String key) {
        return Mc.resource("dynamic/" + key);
    }

    public static boolean has(String key) {
        return LIVE.containsKey(key);
    }

    static int abgr(int argb) {
        return argb & 0xFF00FF00 | (argb & 255) << 16 | argb >> 16 & 255;
    }

    static void upload(String key, int width, int height, int[] argb) {
        DynamicTexture texture = LIVE.get(key);
        if (texture == null || texture.getPixels().getWidth() != width || texture.getPixels().getHeight() != height) {
            texture = new DynamicTexture(width, height, false);
            LIVE.put(key, texture);
            Minecraft.getInstance().getTextureManager().register(id(key), texture);
        }
        write(texture.getPixels(), 0, 0, width, height, argb);
        texture.upload();
    }

    static void uploadPart(String key, int x, int y, int width, int height, int[] argb) {
        DynamicTexture texture = LIVE.get(key);
        if (texture == null) {
            return;
        }
        NativeImage pixels = texture.getPixels();
        write(pixels, x, y, width, height, argb);
        texture.bind();
        pixels.upload(0, x, y, x, y, width, height, false, false);
    }

    private static void write(NativeImage image, int x, int y, int width, int height, int[] argb) {
        for (int i = 0; i < argb.length; i++) {
            image.setPixelRGBA(x + i % width, y + i / width, abgr(argb[i]));
        }
    }

    static void drop(String key) {
        if (LIVE.remove(key) != null) {
            Minecraft.getInstance().getTextureManager().release(id(key));
        }
    }

    private Textures() {}
}
