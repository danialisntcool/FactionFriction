package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.Platform;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class Profiles {
    private static String first;

    static boolean available() {
        return Platform.get().loaded("switchy");
    }

    static void change(ServerPlayer player, boolean second) {
        try {
            Object data = Class.forName("dev.sisby.switchy.duck.SwitchyPlayer").getMethod("switchy$getOrCreatePlayerData").invoke(player);
            if (second) {
                first = (String) data.getClass().getMethod("current").invoke(data);
            }
            data.getClass().getMethod("switchOrCreateProfile", String.class, ServerPlayer.class, Component.class)
                .invoke(data, second ? "understudy" : first, player, Component.empty());
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
    }

    private Profiles() {}
}
