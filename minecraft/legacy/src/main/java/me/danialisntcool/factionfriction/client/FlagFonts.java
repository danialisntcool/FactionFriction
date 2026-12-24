package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.SheetGlyphInfo;
import com.mojang.blaze3d.platform.NativeImage;
import it.unimi.dsi.fastutil.ints.IntSet;
import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.mc.McClient;
import me.danialisntcool.factionfriction.server.NameTags;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class FlagFonts {
    private static final Map<String, int[]> ART = new HashMap<>();
    private static final Map<String, FontSet> SETS = new HashMap<>();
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
        FontSet set = SETS.remove(faction);
        if (set != null) {
            set.close();
        }
    }

    public static FontSet find(ResourceLocation font) {
        if (!font.getNamespace().equals(ModInfo.ID) || !font.getPath().startsWith(NameTags.FONT)) {
            return null;
        }
        String faction = font.getPath().substring(NameTags.FONT.length());
        FontSet set = SETS.get(faction);
        if (set == null) {
            set = McClient.fontSet(Mc.resource("glyph/" + faction), new Provider(ART.getOrDefault(faction, BLANK)));
            SETS.put(faction, set);
        }
        return set;
    }

    private record Provider(int[] art) implements GlyphProvider {
        @Override
        public GlyphInfo getGlyph(int codepoint) {
            return codepoint == NameTags.GLYPH ? new Glyph(art) : null;
        }

        @Override
        public IntSet getSupportedGlyphs() {
            return IntSet.of(NameTags.GLYPH);
        }
    }

    private record Glyph(int[] art) implements GlyphInfo, SheetGlyphInfo {
        @Override
        public float getAdvance() {
            return 9;
        }

        @Override
        public float getShadowOffset() {
            return 0;
        }

        @Override
        public BakedGlyph bake(Function<SheetGlyphInfo, BakedGlyph> stitcher) {
            return stitcher.apply(this);
        }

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
        public void upload(int x, int y) {
            var image = new NativeImage(FlagArt.SIZE, FlagArt.SIZE, false);
            for (int i = 0; i < art.length; i++) {
                image.setPixelRGBA(i % FlagArt.SIZE, i / FlagArt.SIZE, Textures.abgr(art[i]));
            }
            image.upload(0, x, y, true);
        }
    }

    private FlagFonts() {}
}
