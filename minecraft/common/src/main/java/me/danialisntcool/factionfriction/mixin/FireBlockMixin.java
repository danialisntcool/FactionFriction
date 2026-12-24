package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(FireBlock.class)
abstract class FireBlockMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardFire(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo info) {
        if (Guard.stopsFire(level, pos)) {
            if (random.nextInt(3) == 0) {
                level.removeBlock(pos, false);
            } else {
                level.scheduleTick(pos, state.getBlock(), 30 + random.nextInt(10));
            }
            info.cancel();
        }
    }
}
