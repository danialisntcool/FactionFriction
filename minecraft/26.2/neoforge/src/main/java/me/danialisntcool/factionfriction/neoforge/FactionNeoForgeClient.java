package me.danialisntcool.factionfriction.neoforge;

import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.client.BorderRenderer;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.client.FlagRenderer;
import me.danialisntcool.factionfriction.client.GuiCanvas;
import me.danialisntcool.factionfriction.compat.ClientCompat;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.mc.McClient;
import me.danialisntcool.factionfriction.mc.Parcel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

final class FactionNeoForgeClient {
    static void start(IEventBus bus) {
        bus.addListener((RegisterKeyMappingsEvent event) -> {
            event.registerCategory(McClient.CATEGORY);
            for (var key : FactionClient.keys()) {
                event.register(key);
            }
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(ModContent.cloth(), FlagRenderer::new));
        bus.addListener((RegisterGuiLayersEvent event) -> event.registerAboveAll(Mc.resource("hud"), (graphics, delta) -> {
            if (!McClient.hudHidden()) {
                FactionClient.drawHud(new GuiCanvas(graphics), graphics.guiWidth(), graphics.guiHeight());
            }
        }));
        var events = NeoForge.EVENT_BUS;
        events.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> FactionClient.connected());
        events.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            if (FactionClient.state() != null) {
                FactionClient.disconnected();
            }
        });
        events.addListener((SubmitCustomGeometryEvent event) -> BorderRenderer.submit(event.getSubmitNodeCollector(), event.getPoseStack(),
            event.getLevelRenderState().cameraRenderState.pos));
        events.addListener((ClientTickEvent.Post event) -> {
            if (FactionClient.state() == null) {
                FactionClient.prepare(payload -> ClientPacketDistributor.sendToServer(new Parcel(payload)));
                ClientCompat.start();
            }
            FactionClient.tick();
        });
    }

    static void receive(byte[] payload) {
        FactionClient.receive(payload);
    }

    private FactionNeoForgeClient() {}
}

