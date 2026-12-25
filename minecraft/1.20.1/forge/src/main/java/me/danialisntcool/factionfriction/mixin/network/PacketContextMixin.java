package me.danialisntcool.factionfriction.mixin.network;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = NetworkEvent.Context.class, remap = false)
abstract class PacketContextMixin {
    @Shadow(remap = false) public abstract ServerPlayer getSender();

    @ModifyVariable(method = "enqueueWork", at = @At("HEAD"), argsOnly = true, remap = false)
    private Runnable factionfriction$sender(Runnable work) {
        ServerPlayer sender = getSender();
        return sender == null ? work : Guard.as(sender, work);
    }
}
