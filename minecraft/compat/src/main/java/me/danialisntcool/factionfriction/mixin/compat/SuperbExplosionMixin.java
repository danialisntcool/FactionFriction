package me.danialisntcool.factionfriction.mixin.compat;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.ArrayList;
import java.util.Collection;

@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.tools.CustomExplosion", remap = false)
abstract class SuperbExplosionMixin {
    @Shadow(remap = false) @Final private Level level;

    @ModifyVariable(method = "processBlockList", at = @At("HEAD"), argsOnly = true, remap = false)
    private Collection<BlockPos> factionfriction$guardBlast(Collection<BlockPos> blocks) {
        var allowed = new ArrayList<>(blocks);
        Explosion explosion = (Explosion) (Object) this;
        Guard.filterExplosion(level, explosion.getDirectSourceEntity(), explosion.getIndirectSourceEntity(), null, allowed);
        return allowed;
    }
}
