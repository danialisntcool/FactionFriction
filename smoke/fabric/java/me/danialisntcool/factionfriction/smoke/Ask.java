package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.server.Guard;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class Ask {
    static boolean mayUse(ServerPlayer player, BlockPos pos) {
        return UseBlockCallback.EVENT.invoker().interact(player, player.level(), InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)) != InteractionResult.FAIL;
    }

    static boolean mayBreak(ServerPlayer player, BlockPos pos) {
        return PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(player.level(), player, pos, player.level().getBlockState(pos), null);
    }

    static void packet(ServerPlayer player, Runnable work) {
        var server = player.level().getServer();
        var network = new Thread(() -> {
            Guard.packet(player);
            server.execute(work);
            Guard.packetDone(player);
        });
        network.start();
        try {
            network.join();
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }

    static String receiver() {
        return "net.fabricmc.fabric.impl.networking.server.ServerPlayNetworkAddon";
    }

    private Ask() {}
}
