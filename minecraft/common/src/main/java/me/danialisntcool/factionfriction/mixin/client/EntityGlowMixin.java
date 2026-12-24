package me.danialisntcool.factionfriction.mixin.client;

import me.danialisntcool.factionfriction.client.FactionClient;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Entity.class)
abstract class EntityGlowMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void factionfriction$glowColor(CallbackInfoReturnable<Integer> result) {
        Entity entity = (Entity) (Object) this;
        if (FactionClient.glows(entity)) {
            result.setReturnValue(FactionClient.glowColor(entity));
        }
    }
}
