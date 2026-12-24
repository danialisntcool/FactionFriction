package me.danialisntcool.factionfriction.mixin.compat;

import me.danialisntcool.factionfriction.compat.CreateLink;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.AbstractContraptionEntity", remap = false)
abstract class ContraptionEntityMixin {
    @Inject(method = "tickActors", at = @At("HEAD"), remap = false)
    private void factionfriction$bind(CallbackInfo info) {
        CreateLink.ticked((Entity) (Object) this);
    }

    @Inject(method = "shouldActorTrigger", at = @At("RETURN"), cancellable = true, remap = false)
    private void factionfriction$guardActors(@Coerce Object context, StructureTemplate.StructureBlockInfo block, @Coerce Object actor, Vec3 position,
                                             BlockPos grid, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() && CreateLink.trespasses((Entity) (Object) this, grid)) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "handlePlayerInteraction", at = @At("HEAD"), cancellable = true, remap = false)
    private void factionfriction$guardControls(Player player, BlockPos pos, Direction side, InteractionHand hand, CallbackInfoReturnable<Boolean> result) {
        if (Guard.stopsTouching(player, (Entity) (Object) this, false)) {
            result.setReturnValue(false);
        }
    }

    @Inject(method = "disassemble", at = @At("HEAD"), cancellable = true, remap = false)
    private void factionfriction$guardDisassembly(CallbackInfo info) {
        Entity entity = (Entity) (Object) this;
        if (CreateLink.trespasses(entity, entity.blockPosition())) {
            info.cancel();
        } else {
            CreateLink.discarded(entity);
        }
    }
}
