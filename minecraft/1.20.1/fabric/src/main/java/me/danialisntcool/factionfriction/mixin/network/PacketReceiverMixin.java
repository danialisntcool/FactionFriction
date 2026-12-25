package me.danialisntcool.factionfriction.mixin.network;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.fabricmc.fabric.impl.networking.server.ServerPlayNetworkAddon", remap = false)
abstract class PacketReceiverMixin {
    @Shadow(remap = false) @Final private ServerGamePacketListenerImpl handler;

    @Inject(method = "receive", at = @At("HEAD"), remap = false)
    private void factionfriction$begin(CallbackInfo info) {
        Guard.packet(handler.player);
    }

    @Inject(method = "receive", at = @At("RETURN"), remap = false)
    private void factionfriction$finish(CallbackInfo info) {
        Guard.packetDone(handler.player);
    }
}
