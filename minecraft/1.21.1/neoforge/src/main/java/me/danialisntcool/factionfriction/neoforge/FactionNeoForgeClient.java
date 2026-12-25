package me.danialisntcool.factionfriction.neoforge;

import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.client.BorderRenderer;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.client.FlagRenderer;
import me.danialisntcool.factionfriction.client.GuiCanvas;
import me.danialisntcool.factionfriction.compat.ClientCompat;
import me.danialisntcool.factionfriction.mc.Mc;
import me.danialisntcool.factionfriction.mc.Parcel;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

final class FactionNeoForgeClient {
    static void start(IEventBus bus) {
        bus.addListener((RegisterKeyMappingsEvent event) -> {
            for (var key : FactionClient.keys()) {
                event.register(key);
            }
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(ModContent.cloth(), FlagRenderer::new));
        bus.addListener((RegisterGuiLayersEvent event) -> event.registerAboveAll(Mc.resource("hud"), (graphics, delta) -> {
            if (!Minecraft.getInstance().options.hideGui) {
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
        events.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
                BorderRenderer.draw(event.getPoseStack(), event.getCamera().getPosition());
            }
        });
        events.addListener((ClientTickEvent.Post event) -> {
            if (FactionClient.state() == null) {
                FactionClient.prepare(payload -> PacketDistributor.sendToServer(new Parcel(payload)));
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
