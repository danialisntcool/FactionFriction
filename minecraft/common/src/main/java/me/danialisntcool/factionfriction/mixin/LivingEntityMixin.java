package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @Inject(method = "releaseUsingItem", at = @At("HEAD"))
    private void factionfriction$beginRelease(CallbackInfo info) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (!entity.level().isClientSide()) {
            Guard.enter(entity, null, null);
        }
    }

    @Inject(method = "releaseUsingItem", at = @At("RETURN"))
    private void factionfriction$finishRelease(CallbackInfo info) {
        if (!((LivingEntity) (Object) this).level().isClientSide()) {
            Guard.leave(this);
        }
    }
}
