package me.danialisntcool.factionfriction.core.client;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public interface ClientPort {
    void send(byte[] payload);

    String translate(String key, Object... args);

    boolean hasText(String key);

    String language();

    default String count(String key, int amount, Object... args) {
        String single = key + ".one";
        return translate(amount == 1 && hasText(single) ? single : key, args);
    }

    void texture(String key, int width, int height, int[] argb);

    void texturePart(String key, int x, int y, int width, int height, int[] argb);

    void dropTexture(String key);

    String clipboard();

    void clipboard(String text);

    void pickImage(Consumer<Path> chosen);

    void click();

    void savePrefs();

    void show(me.danialisntcool.factionfriction.core.ui.View view);

    void close();

    UUID account();

    String world();

    double playerX();

    double playerZ();

    Eye eye();

    boolean sample(int chunkX, int chunkZ, int[] argb);

    List<String> onlineNames();

    void announce(String text, int color);

    void talk(FactionCard faction, String name, String text);

    void chime(me.danialisntcool.factionfriction.core.net.ToClient.Tone tone);
}
