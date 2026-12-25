package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @Inject(method = "die", at = @At("HEAD"))
    private void factionfriction$scoreDeath(DamageSource source, CallbackInfo info) {
        Guard.died((ServerPlayer) (Object) this, source);
    }

    @Inject(method = "doTick", at = @At("HEAD"))
    private void factionfriction$beginTick(CallbackInfo info) {
        Guard.enter((ServerPlayer) (Object) this, null, null);
    }

    @Inject(method = "doTick", at = @At("RETURN"))
    private void factionfriction$finishTick(CallbackInfo info) {
        Guard.leave(this);
    }
}
