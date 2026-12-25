package me.danialisntcool.factionfriction.mixin.network;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "net.neoforged.neoforge.network.handling.ServerPayloadContext", remap = false)
abstract class PacketContextMixin {
    @ModifyVariable(method = "enqueueWork(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"), argsOnly = true, remap = false)
    private Runnable factionfriction$sender(Runnable work) {
        return ((IPayloadContext) (Object) this).listener() instanceof ServerGamePacketListenerImpl game ? Guard.as(game.player, work) : work;
    }
}
