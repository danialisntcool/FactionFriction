package me.danialisntcool.factionfriction.mixin.network;

import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.thread.BlockableEventLoop;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BlockableEventLoop.class)
abstract class ServerTaskMixin {
    @ModifyVariable(method = "execute", at = @At("HEAD"), argsOnly = true)
    private Runnable factionfriction$sender(Runnable work) {
        return (Object) this instanceof MinecraftServer ? Guard.attributed(work) : work;
    }
}
