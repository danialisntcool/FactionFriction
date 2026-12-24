package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ArmorStand.class)
abstract class ArmorStandMixin {
    @Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardStand(Player player, Vec3 where, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        if (Guard.stopsTouching(player, (Entity) (Object) this, false)) {
            result.setReturnValue(InteractionResult.FAIL);
        }
    }
}
