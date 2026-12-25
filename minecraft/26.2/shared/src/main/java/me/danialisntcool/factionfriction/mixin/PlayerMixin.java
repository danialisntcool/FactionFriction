package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import me.danialisntcool.factionfriction.server.NameTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
abstract class PlayerMixin {
    @Inject(method = "interactOn", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardInteract(Entity target, InteractionHand hand, Vec3 where, CallbackInfoReturnable<InteractionResult> result) {
        if (Guard.stopsTouching((Player) (Object) this, target, false)) {
            result.setReturnValue(InteractionResult.FAIL);
        } else if ((Object) this instanceof ServerPlayer player) {
            Guard.enter(player, null, null);
        }
    }

    @Inject(method = "interactOn", at = @At("RETURN"))
    private void factionfriction$finishInteract(Entity target, InteractionHand hand, Vec3 where, CallbackInfoReturnable<InteractionResult> result) {
        if ((Object) this instanceof ServerPlayer player) {
            Guard.leave(player);
        }
    }

    @Inject(method = "mayUseItemAt", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardItem(BlockPos pos, Direction side, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        Player player = (Player) (Object) this;
        if (Guard.stopsBuilding(player, player.level(), pos)) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardAttack(Entity target, CallbackInfo info) {
        if (Guard.stopsTouching((Player) (Object) this, target, true)) {
            info.cancel();
        } else if ((Object) this instanceof ServerPlayer player) {
            Guard.enter(player, null, null);
        }
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void factionfriction$finishAttack(Entity target, CallbackInfo info) {
        if ((Object) this instanceof ServerPlayer player) {
            Guard.leave(player);
        }
    }

    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void factionfriction$nameTag(CallbackInfoReturnable<Component> result) {
        if ((Object) this instanceof ServerPlayer player) {
            result.setReturnValue(NameTags.chat(player, result.getReturnValue()));
        }
    }
}
