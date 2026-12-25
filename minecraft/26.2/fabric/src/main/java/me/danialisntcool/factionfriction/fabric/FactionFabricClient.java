package me.danialisntcool.factionfriction.fabric;

import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.client.BorderRenderer;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.client.FlagRenderer;
import me.danialisntcool.factionfriction.client.GuiCanvas;
import me.danialisntcool.factionfriction.compat.ClientCompat;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.mc.McClient;
import me.danialisntcool.factionfriction.mc.Parcel;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class FactionFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category.register(Mc.resource("main"));
        for (var key : FactionClient.keys()) {
            KeyMappingHelper.registerKeyMapping(key);
        }
        BlockEntityRenderers.register(ModContent.cloth(), FlagRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(Parcel.TYPE, (parcel, context) -> FactionClient.receive(parcel.data()));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> FactionClient.connected());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(FactionClient::disconnected));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (FactionClient.state() == null) {
                FactionClient.prepare(payload -> ClientPlayNetworking.send(new Parcel(payload)));
                ClientCompat.start();
            }
            FactionClient.tick();
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> BorderRenderer.submit(context.submitNodeCollector(), context.poseStack(),
            context.levelState().cameraRenderState.pos));
        HudElementRegistry.addLast(Mc.resource("hud"), (graphics, delta) -> {
            if (!McClient.hudHidden()) {
                FactionClient.drawHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight());
            }
        });
    }
}

