package me.danialisntcool.factionfriction.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import me.danialisntcool.factionfriction.client.FactionClient;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(KeyMapping.class)
abstract class KeyMappingMixin {
    @Inject(method = "click", at = @At("HEAD"), cancellable = true)
    private static void factionfriction$claimKey(InputConstants.Key key, CallbackInfo info) {
        if (FactionClient.claimKey(key)) {
            info.cancel();
        }
    }
}
