package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BlockItem.class)
abstract class BlockItemMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardPlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> result) {
        if (Guard.stopsBuilding(context.getPlayer(), context.getLevel(), context.getClickedPos())) {
            result.setReturnValue(InteractionResult.FAIL);
        }
    }
}
