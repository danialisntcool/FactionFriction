package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;

final class Ask {
    static boolean mayUse(ServerPlayer player, BlockPos pos) {
        return !MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    static boolean mayBreak(ServerPlayer player, BlockPos pos) {
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(player.level(), pos, player.level().getBlockState(pos), player));
    }

    static void packet(ServerPlayer player, Runnable work) {
        Guard.as(player, work).run();
    }

    static String receiver() {
        return "net.minecraftforge.network.NetworkEvent$Context";
    }

    private Ask() {}
}
