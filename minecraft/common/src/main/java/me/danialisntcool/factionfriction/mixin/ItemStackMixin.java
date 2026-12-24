package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void factionfriction$guardTool(UseOnContext context, CallbackInfoReturnable<InteractionResult> result) {
        if (!(((ItemStack) (Object) this).getItem() instanceof BlockItem)
            && Guard.stopsBuilding(context.getPlayer(), context.getLevel(), context.getClickedPos())) {
            result.setReturnValue(InteractionResult.FAIL);
        }
    }
}
