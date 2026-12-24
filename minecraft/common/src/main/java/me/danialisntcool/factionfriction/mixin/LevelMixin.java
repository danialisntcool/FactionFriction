package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Level.class)
abstract class LevelMixin {
    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardDestroy(BlockPos pos, boolean drop, Entity breaker, int depth, CallbackInfoReturnable<Boolean> result) {
        if (Guard.stopsDestroying((Level) (Object) this, pos, breaker)) {
            result.setReturnValue(false);
        }
    }
}
