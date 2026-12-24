package me.danialisntcool.factionfriction.mixin.compat;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.DeployerHandler", remap = false)
abstract class DeployerHandlerMixin {
    @Inject(method = "tryHarvestBlock", at = @At("HEAD"), cancellable = true, remap = false)
    private static void factionfriction$guardDeployer(ServerPlayer player, ServerPlayerGameMode mode, BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        if (Guard.stopsBuilding(player, player.level(), pos)) {
            result.setReturnValue(false);
        }
    }
}
