package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.world.entity.monster.EnderMan$EndermanLeaveBlockGoal")
abstract class EnderManLeaveMixin {
    @Shadow @Final private EnderMan enderman;

    @Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardEnderman(CallbackInfoReturnable<Boolean> result) {
        if (Guard.stopsGriefing(enderman, enderman.blockPosition())) {
            result.setReturnValue(false);
        }
    }
}
