package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(FarmBlock.class)
abstract class FarmBlockMixin {
    @Inject(method = "fallOn", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardCrops(Level level, BlockState state, BlockPos pos, Entity entity, float distance, CallbackInfo info) {
        if (Guard.stopsGriefing(entity, pos)) {
            info.cancel();
        }
    }
}
