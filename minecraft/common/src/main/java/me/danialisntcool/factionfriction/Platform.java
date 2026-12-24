package me.danialisntcool.factionfriction;

import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;

public interface Platform {
    Path configFolder();

    boolean loaded(String mod);

    boolean dedicatedServer();

    boolean reaches(ServerPlayer player);

    void send(ServerPlayer player, byte[] payload);

    final class Holder {
        private static Platform current;

        private Holder() {}
    }

    static void use(Platform platform) {
        Holder.current = platform;
    }

    static Platform get() {
        return Holder.current;
    }
}
