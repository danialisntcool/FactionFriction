package me.danialisntcool.factionfriction.forge;

import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.client.BorderRenderer;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.client.FlagRenderer;
import me.danialisntcool.factionfriction.client.GuiCanvas;
import me.danialisntcool.factionfriction.compat.ClientCompat;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;

final class FactionForgeClient {
    static void start(IEventBus bus) {
        bus.addListener((RegisterKeyMappingsEvent event) -> {
            for (var key : FactionClient.keys()) {
                event.register(key);
            }
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(ModContent.cloth(), FlagRenderer::new));
        bus.addListener((RegisterGuiOverlaysEvent event) -> event.registerAboveAll("hud", (gui, graphics, partial, width, height) -> {
            if (!Minecraft.getInstance().options.hideGui) {
                FactionClient.drawHud(new GuiCanvas(graphics), width, height);
            }
        }));
        var events = MinecraftForge.EVENT_BUS;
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
        events.addListener((TickEvent.ClientTickEvent event) -> {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            if (FactionClient.state() == null) {
                FactionClient.prepare(payload -> FactionForge.CHANNEL.sendToServer(new FactionForge.ToServerParcel(payload)));
                ClientCompat.start();
            }
            FactionClient.tick();
        });
    }

    static void receive(byte[] payload) {
        FactionClient.receive(payload);
    }

    private FactionForgeClient() {}
}
