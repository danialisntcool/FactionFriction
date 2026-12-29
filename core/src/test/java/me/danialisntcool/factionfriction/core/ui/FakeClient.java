package me.danialisntcool.factionfriction.core.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.danialisntcool.factionfriction.core.client.ClientPort;
import me.danialisntcool.factionfriction.core.client.Eye;
import me.danialisntcool.factionfriction.core.client.FactionCard;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

public final class FakeClient implements ClientPort {
    private static final JsonObject LANG = texts();
    public static final Set<String> MISSING = Collections.synchronizedSet(new TreeSet<>());

    public final Map<String, BufferedImage> textures = new HashMap<>();
    public final List<byte[]> sent = new ArrayList<>();
    public final List<String> talk = new ArrayList<>();
    public final UUID account;
    public View shown;
    public String clipboard = "";
    public boolean closed;

    public FakeClient(UUID account) {
        this.account = account;
    }

    private static JsonObject texts() {
        try {
            return JsonParser.parseString(Files.readString(Path.of(System.getProperty("ff.lang")))).getAsJsonObject();
        } catch (IOException missing) {
            throw new IllegalStateException(missing);
        }
    }

    @Override
    public void send(byte[] payload) {
        sent.add(payload);
    }

    @Override
    public String translate(String key, Object... args) {
        var entry = LANG.get("factionfriction." + key);
        if (entry == null) {
            MISSING.add(key);
            return key;
        }
        return String.format(entry.getAsString(), args);
    }

    @Override
    public String language() {
        return Path.of(System.getProperty("ff.lang")).getFileName().toString().replace(".json", "");
    }

    @Override
    public boolean hasText(String key) {
        return LANG.has("factionfriction." + key);
    }

    @Override
    public void texture(String key, int width, int height, int[] argb) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, argb, 0, width);
        textures.put(key, image);
    }

    @Override
    public void texturePart(String key, int x, int y, int width, int height, int[] argb) {
        textures.get(key).setRGB(x, y, width, height, argb, 0, width);
    }

    @Override
    public void dropTexture(String key) {
        textures.remove(key);
    }

    @Override
    public String clipboard() {
        return clipboard;
    }

    @Override
    public void clipboard(String text) {
        clipboard = text;
    }

    @Override
    public void pickImage(Consumer<Path> chosen) {}

    @Override
    public void click() {}

    @Override
    public void savePrefs() {}

    @Override
    public void show(View view) {
        if (shown != null && shown != view) {
            shown.closed();
        }
        shown = view;
    }

    @Override
    public void close() {
        closed = true;
    }

    @Override
    public UUID account() {
        return account;
    }

    @Override
    public String world() {
        return "minecraft:overworld";
    }

    @Override
    public double playerX() {
        return 24;
    }

    @Override
    public double playerZ() {
        return 24;
    }

    @Override
    public Eye eye() {
        return new Eye(24, 70, 24, 0, 0, 70);
    }

    @Override
    public boolean sample(int chunkX, int chunkZ, int[] argb) {
        if (Math.abs(chunkX) > 13 || Math.abs(chunkZ) > 10) {
            return false;
        }
        for (int i = 0; i < argb.length; i++) {
            double x = chunkX * 16 + (i & 15);
            double z = chunkZ * 16 + (i >> 4);
            double height = Math.sin(x / 37) + Math.cos(z / 29) + Math.sin((x + z) / 61) * 0.8;
            int light = 228 + (int) (Math.sin(x * 1.7 + z * 0.9) * 12);
            int base = height < -0.9 ? 0x3F76C4 : height < -0.7 ? 0xDCCF97 : height < 1.2 ? 0x6E9A3F : 0x4B7A32;
            argb[i] = 0xFF000000 | (base >> 16 & 255) * light / 255 << 16 | (base >> 8 & 255) * light / 255 << 8 | (base & 255) * light / 255;
        }
        return true;
    }

    @Override
    public List<String> onlineNames() {
        return List.of("Ada", "Bea", "Cy", "Marlowe", "Quill", "Tamsin");
    }

    @Override
    public void announce(String text, int color) {}

    @Override
    public void talk(FactionCard faction, String name, String text) {
        talk.add("[" + faction.tag() + "] " + name + ": " + text);
    }

    @Override
    public void chime(me.danialisntcool.factionfriction.core.net.ToClient.Tone tone) {}
}
