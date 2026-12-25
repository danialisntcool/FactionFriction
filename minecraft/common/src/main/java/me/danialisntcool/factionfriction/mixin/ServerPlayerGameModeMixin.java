package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
abstract class ServerPlayerGameModeMixin {
    @Shadow @Final protected ServerPlayer player;

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"))
    private void factionfriction$beginHit(CallbackInfo info) {
        Guard.enter(player, null, null);
    }

    @Inject(method = "handleBlockBreakAction", at = @At("RETURN"))
    private void factionfriction$finishHit(CallbackInfo info) {
        Guard.leave(player);
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardBreak(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        if (Guard.stopsBreaking(player, pos)) {
            result.setReturnValue(false);
        } else {
            Guard.enter(player, null, pos.immutable());
        }
    }

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void factionfriction$finishBreak(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        Guard.leave(player);
    }

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardUse(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hit,
                                          CallbackInfoReturnable<InteractionResult> result) {
        if (Guard.stopsUsing(user, level, hit.getBlockPos())) {
            result.setReturnValue(InteractionResult.FAIL);
        } else {
            Guard.enter(user, null, null);
        }
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void factionfriction$finishUse(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, BlockHitResult hit,
                                           CallbackInfoReturnable<InteractionResult> result) {
        Guard.leave(user);
    }

    @Inject(method = "useItem", at = @At("HEAD"))
    private void factionfriction$beginItem(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        Guard.enter(user, null, null);
    }

    @Inject(method = "useItem", at = @At("RETURN"))
    private void factionfriction$finishItem(ServerPlayer user, Level level, ItemStack stack, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        Guard.leave(user);
    }
}
