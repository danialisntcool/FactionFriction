package me.danialisntcool.factionfriction.mixin;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(ServerExplosion.class)
abstract class ServerExplosionMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private Entity source;
    @Shadow @Final private DamageSource damageSource;

    @Shadow public abstract LivingEntity getIndirectSourceEntity();

    @Inject(method = "calculateExplodedPositions", at = @At("RETURN"), cancellable = true)
    private void factionfriction$guardExplosion(CallbackInfoReturnable<List<BlockPos>> result) {
        var blocks = new ArrayList<>(result.getReturnValue());
        Guard.filterExplosion(level, source, getIndirectSourceEntity(), damageSource, blocks);
        result.setReturnValue(blocks);
    }
}
