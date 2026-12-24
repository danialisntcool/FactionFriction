package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Entity.class)
abstract class EntityMixin {
    @Inject(method = "isInvulnerableToBase", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardDamage(DamageSource source, CallbackInfoReturnable<Boolean> result) {
        if (Guard.stopsDamage((Entity) (Object) this, source)) {
            result.setReturnValue(true);
        }
    }

    @Inject(method = "isAlliedTo(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void factionfriction$friends(Entity other, CallbackInfoReturnable<Boolean> result) {
        if (other != null && Guard.friends((Entity) (Object) this, other)) {
            result.setReturnValue(true);
        }
    }
}
