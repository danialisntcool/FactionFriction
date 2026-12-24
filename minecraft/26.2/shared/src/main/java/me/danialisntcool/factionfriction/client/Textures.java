package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

public final class Textures {
    private static final Map<String, DynamicTexture> LIVE = new HashMap<>();

    public static Identifier id(String key) {
        return Mc.resource("dynamic/" + key);
    }

    public static boolean has(String key) {
        return LIVE.containsKey(key);
    }

    static void upload(String key, int width, int height, int[] argb) {
        DynamicTexture texture = LIVE.get(key);
        if (texture == null || texture.getPixels().getWidth() != width || texture.getPixels().getHeight() != height) {
            texture = new DynamicTexture(() -> "Faction Friction " + key, width, height, false);
            LIVE.put(key, texture);
            Minecraft.getInstance().getTextureManager().register(id(key), texture);
        }
        write(texture.getPixels(), 0, 0, width, argb);
        texture.upload();
    }

    static void uploadPart(String key, int x, int y, int width, int height, int[] argb) {
        DynamicTexture texture = LIVE.get(key);
        if (texture == null) {
            return;
        }
        write(texture.getPixels(), x, y, width, argb);
        try (var tile = new NativeImage(width, height, false)) {
            write(tile, 0, 0, width, argb);
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.getTexture(), tile, 0, 0, x, y);
        }
    }

    private static void write(NativeImage image, int x, int y, int width, int[] argb) {
        for (int i = 0; i < argb.length; i++) {
            image.setPixel(x + i % width, y + i / width, argb[i]);
        }
    }

    static void drop(String key) {
        if (LIVE.remove(key) != null) {
            Minecraft.getInstance().getTextureManager().release(id(key));
        }
    }

    private Textures() {}
}
