package me.danialisntcool.factionfriction.mixin.client;

import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.mc.McClient;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void factionfriction$tabName(PlayerInfo info, CallbackInfoReturnable<Component> result) {
        result.setReturnValue(FactionClient.tabName(McClient.account(info), result.getReturnValue()));
    }
}
