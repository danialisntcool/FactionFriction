package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class BlockEntityTickMixin {
    @Shadow @Final private BlockEntity blockEntity;

    @Inject(method = "tick", at = @At("HEAD"))
    private void factionfriction$beginMachine(CallbackInfo info) {
        if (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) {
            Guard.enter(null, blockEntity, null);
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void factionfriction$finishMachine(CallbackInfo info) {
        if (blockEntity.getLevel() != null && !blockEntity.getLevel().isClientSide()) {
            Guard.leave(blockEntity);
        }
    }
}
