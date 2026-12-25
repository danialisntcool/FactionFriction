package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void factionfriction$beginLevel(CallbackInfo info) {
        Guard.resetActions();
    }

    @Inject(method = "tickNonPassenger", at = @At("HEAD"))
    private void factionfriction$beginEntity(Entity entity, CallbackInfo info) {
        Guard.enter(entity, null, null);
    }

    @Inject(method = "tickNonPassenger", at = @At("RETURN"))
    private void factionfriction$finishEntity(Entity entity, CallbackInfo info) {
        Guard.leave(entity);
    }

    @Inject(method = "tickPassenger", at = @At("HEAD"))
    private void factionfriction$beginRider(Entity vehicle, Entity rider, CallbackInfo info) {
        Guard.enter(rider, null, null);
    }

    @Inject(method = "tickPassenger", at = @At("RETURN"))
    private void factionfriction$finishRider(Entity vehicle, Entity rider, CallbackInfo info) {
        Guard.leave(rider);
    }

    @Inject(method = "addFreshEntity", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardSpawn(Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (Guard.stopsSpawning((ServerLevel) (Object) this, entity)) {
            result.setReturnValue(false);
        }
    }
}
