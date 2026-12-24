package me.danialisntcool.factionfriction.mixin.compat;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiPredicate;

@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.tools.SeekTool", remap = false)
abstract class SeekToolMixin {
    @Shadow(remap = false) @Final @Mutable public static BiPredicate<Entity, Entity> IN_SAME_TEAM;

    @Inject(method = "<clinit>", at = @At("TAIL"), remap = false)
    private static void factionfriction$knowFriends(CallbackInfo info) {
        BiPredicate<Entity, Entity> teams = IN_SAME_TEAM;
        IN_SAME_TEAM = (self, target) -> teams.test(self, target) || self != null && target != null && Guard.friends(self, target);
    }
}
