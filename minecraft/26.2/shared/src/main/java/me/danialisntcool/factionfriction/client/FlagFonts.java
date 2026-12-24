package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.server.NameTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.util.RandomSource;

import java.util.HashMap;
import java.util.Map;

public final class FlagFonts {
    private static final Map<String, int[]> ART = new HashMap<>();
    private static final Map<String, Entry> GLYPHS = new HashMap<>();
    private static final int[] BLANK = new int[FlagArt.PIXELS];

    static void replace(String faction, int[] art) {
        ART.put(faction, art.clone());
        close(faction);
    }

    static void drop(String faction) {
        ART.remove(faction);
        close(faction);
    }

    private static void close(String faction) {
        Entry entry = GLYPHS.remove(faction);
        if (entry != null) {
            entry.stitcher.close();
        }
    }

    public static GlyphSource find(FontDescription font) {
        if (!(font instanceof FontDescription.Resource resource) || !resource.id().getNamespace().equals(ModInfo.ID)
            || !resource.id().getPath().startsWith(NameTags.FONT)) {
            return null;
        }
        String faction = resource.id().getPath().substring(NameTags.FONT.length());
        return GLYPHS.computeIfAbsent(faction, FlagFonts::create);
    }

    private static Entry create(String faction) {
        var stitcher = new GlyphStitcher(Minecraft.getInstance().getTextureManager(), Mc.resource("glyph/" + faction));
        return new Entry(stitcher, stitcher.stitch(GlyphInfo.simple(9), new Bitmap(ART.getOrDefault(faction, BLANK))));
    }

    private record Entry(GlyphStitcher stitcher, BakedGlyph glyph) implements GlyphSource {
        @Override
        public BakedGlyph getGlyph(int codepoint) {
            return glyph;
        }

        @Override
        public BakedGlyph getRandomGlyph(RandomSource random, int width) {
            return glyph;
        }
    }

    private record Bitmap(int[] art) implements GlyphBitmap {
        @Override
        public int getPixelWidth() {
            return FlagArt.SIZE;
        }

        @Override
        public int getPixelHeight() {
            return FlagArt.SIZE;
        }

        @Override
        public boolean isColored() {
            return true;
        }

        @Override
        public float getOversample() {
            return FlagArt.SIZE / 8f;
        }

        @Override
        public void upload(int x, int y, GpuTexture texture) {
            try (var image = new NativeImage(FlagArt.SIZE, FlagArt.SIZE, false)) {
                for (int i = 0; i < art.length; i++) {
                    image.setPixel(i % FlagArt.SIZE, i / FlagArt.SIZE, art[i]);
                }
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image, 0, 0, x, y);
            }
        }
    }

    private FlagFonts() {}
}
