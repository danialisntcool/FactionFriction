package me.danialisntcool.factionfriction.mixin.client;

import me.danialisntcool.factionfriction.client.FactionClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
abstract class AbstractClientPlayerMixin {
    @Inject(method = "getDisplayName", at = @At("RETURN"), cancellable = true)
    private void factionfriction$headName(CallbackInfoReturnable<Component> result) {
        if ((Object) this instanceof AbstractClientPlayer player) {
            result.setReturnValue(FactionClient.headName(player, result.getReturnValue()));
        }
    }
}
