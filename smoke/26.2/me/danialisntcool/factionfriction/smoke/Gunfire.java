package me.danialisntcool.factionfriction.smoke;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

final class Gunfire {
    static boolean available() {
        return false;
    }

    static void draw(ServerPlayer player) {}

    static Object fire(ServerPlayer player, float pitch, float yaw) {
        return null;
    }

    static boolean breaks(BlockState state) {
        return false;
    }

    private Gunfire() {}
}
