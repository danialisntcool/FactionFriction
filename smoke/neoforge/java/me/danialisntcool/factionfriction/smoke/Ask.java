package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class Ask {
    static boolean mayUse(ServerPlayer player, BlockPos pos) {
        return !NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false))).isCanceled();
    }

    static boolean mayBreak(ServerPlayer player, BlockPos pos) {
        for (String name : new String[] {"level.block.BreakBlockEvent", "level.BlockEvent$BreakEvent"}) {
            try {
                Object event = Class.forName("net.neoforged.neoforge.event." + name).getConstructor(Level.class, BlockPos.class, BlockState.class, Player.class)
                    .newInstance(player.level(), pos, player.level().getBlockState(pos), player);
                NeoForge.EVENT_BUS.post((Event) event);
                return !((ICancellableEvent) event).isCanceled();
            } catch (ClassNotFoundException other) {
                continue;
            } catch (ReflectiveOperationException changed) {
                throw new IllegalStateException(changed);
            }
        }
        throw new IllegalStateException("No break event");
    }

    static void packet(ServerPlayer player, Runnable work) {
        Guard.as(player, work).run();
    }

    static String receiver() {
        return "net.neoforged.neoforge.network.handling.ServerPayloadContext";
    }

    private Ask() {}
}
