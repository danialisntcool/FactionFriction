package me.danialisntcool.factionfriction.fabric;

import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.client.BorderRenderer;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.client.FlagRenderer;
import me.danialisntcool.factionfriction.client.GuiCanvas;
import me.danialisntcool.factionfriction.compat.ClientCompat;
import me.danialisntcool.factionfriction.mc.Mc;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class FactionFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        for (var key : FactionClient.keys()) {
            KeyBindingHelper.registerKeyBinding(key);
        }
        BlockEntityRenderers.register(ModContent.cloth(), FlagRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(Mc.resource("main"), (client, handler, buffer, sender) -> {
            byte[] payload = buffer.readByteArray();
            client.execute(() -> FactionClient.receive(payload));
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> FactionClient.connected());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(FactionClient::disconnected));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (FactionClient.state() == null) {
                FactionClient.prepare(payload -> ClientPlayNetworking.send(Mc.resource("main"), PacketByteBufs.create().writeByteArray(payload)));
                ClientCompat.start();
            }
            FactionClient.tick();
        });
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> BorderRenderer.draw(context.matrixStack(), context.camera().getPosition()));
        HudRenderCallback.EVENT.register((graphics, delta) -> {
            if (!Minecraft.getInstance().options.hideGui) {
                FactionClient.drawHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight());
            }
        });
    }
}
