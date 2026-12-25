package me.danialisntcool.factionfriction.mixin.compat;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleMotionUtils", remap = false)
abstract class VehicleCollisionMixin {
    @Inject(method = "collideBlocks", at = @At("HEAD"), remap = false)
    private static void factionfriction$driving(@Coerce Entity vehicle, CallbackInfo info) {
        if (!vehicle.level().isClientSide()) {
            Guard.enter(vehicle, null, null);
        }
    }

    @Inject(method = "collideBlocks", at = @At("RETURN"), remap = false)
    private static void factionfriction$stopped(@Coerce Entity vehicle, CallbackInfo info) {
        if (!vehicle.level().isClientSide()) {
            Guard.leave(vehicle);
        }
    }
}
