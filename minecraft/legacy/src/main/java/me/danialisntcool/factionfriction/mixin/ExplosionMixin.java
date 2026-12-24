package me.danialisntcool.factionfriction.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Explosion.class)
abstract class ExplosionMixin {
    @Shadow @Final private Level level;
    @Shadow @Final private Entity source;
    @Shadow @Final private DamageSource damageSource;
    @Shadow @Final private ObjectArrayList<BlockPos> toBlow;

    @Shadow public abstract LivingEntity getIndirectSourceEntity();

    @Inject(method = "finalizeExplosion", at = @At("HEAD"))
    private void factionfriction$guardExplosion(boolean particles, CallbackInfo info) {
        Guard.filterExplosion(level, source, getIndirectSourceEntity(), damageSource, toBlow);
    }
}
