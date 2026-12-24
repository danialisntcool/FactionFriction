package me.danialisntcool.factionfriction.mixin.client;

import me.danialisntcool.factionfriction.client.FactionClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void factionfriction$teammateGlow(Entity entity, CallbackInfoReturnable<Boolean> result) {
        if (FactionClient.glows(entity)) {
            result.setReturnValue(true);
        }
    }
}
