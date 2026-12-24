package me.danialisntcool.factionfriction.mixin.compat;

import me.danialisntcool.factionfriction.compat.CreateLink;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity", remap = false)
abstract class KineticBreakerMixin {
    @Shadow(remap = false) protected BlockPos breakingPos;

    @Inject(method = "canBreak", at = @At("HEAD"), cancellable = true, remap = false)
    private void factionfriction$guardDrill(BlockState state, float hardness, CallbackInfoReturnable<Boolean> result) {
        BlockEntity drill = (BlockEntity) (Object) this;
        if (CreateLink.drillTrespasses(drill.getLevel(), drill.getBlockPos(), breakingPos)) {
            result.setReturnValue(false);
        }
    }
}
