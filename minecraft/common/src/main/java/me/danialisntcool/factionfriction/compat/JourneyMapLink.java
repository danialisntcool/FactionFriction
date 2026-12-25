package me.danialisntcool.factionfriction.compat;

import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.display.PolygonOverlay;
import journeymap.api.v2.client.model.ShapeProperties;
import journeymap.api.v2.client.util.PolygonHelper;
import journeymap.api.v2.common.event.FullscreenEventRegistry;
import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.core.ModInfo;
import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;

import java.util.List;
import java.util.Locale;
import java.util.Set;

final class JourneyMapLink {
    private static final int HEIGHT = 64;

    private static IClientAPI map;
    private static boolean stale = true;
    private static String shownWorld = "";
    private static boolean shown;
    private static int shownOpacity;

    static ClientCompat.MapLink live() {
        return new ClientCompat.MapLink() {
            @Override
            public void changed(String world, Set<Long> regions) {
                stale = true;
            }

            @Override
            public void tick() {
                if (map != null) {
                    refresh();
                }
            }
        };
    }

    static void start(IClientAPI api) {
        map = api;
        FullscreenEventRegistry.FULLSCREEN_POPUP_MENU_EVENT.subscribe(ModInfo.ID, event -> {
            for (LandAction action : LandAction.values()) {
                if (MapTint.allowed(action) && FactionClient.state().prefs.journeyMap.get()) {
                    event.getPopupMenu().addMenuItem("factionfriction.map_action." + action.name().toLowerCase(Locale.ROOT), pos -> {
                        var chunks = List.of(ChunkRef.pack(pos.getX() >> 4, pos.getZ() >> 4));
                        MapTint.send(action, FactionClient.state().port.world(), chunks);
                    });
                }
            }
        });
    }

    private JourneyMapLink() {}

    private static void refresh() {
        ClientState state = FactionClient.state();
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        String world = Mc.dimension(level);
        boolean enabled = state.prefs.journeyMap.get();
        if (!stale && world.equals(shownWorld) && enabled == shown && shownOpacity == state.prefs.claimOpacity.get()) {
            return;
        }
        stale = false;
        shownWorld = world;
        shown = enabled;
        shownOpacity = state.prefs.claimOpacity.get();
        map.removeAll(ModInfo.ID);
        if (!enabled) {
            return;
        }
        float opacity = state.prefs.claimOpacity.get() / 100f;
        for (FactionCard card : state.cards()) {
            var land = state.land.land(world, card.id()).stream().map(chunk -> new ChunkPos(chunk.x(), chunk.z())).toList();
            if (land.isEmpty()) {
                continue;
            }
            var look = new ShapeProperties().setFillColor(card.color()).setFillOpacity(opacity)
                .setStrokeColor(card.color()).setStrokeOpacity(1).setStrokeWidth(2);
            for (var area : PolygonHelper.createChunksPolygon(land, HEIGHT)) {
                var overlay = new PolygonOverlay(ModInfo.ID, level.dimension(), look, area);
                overlay.setOverlayGroupName(Component.translatable("factionfriction.menu.claims").getString()).setTitle(card.name() + " [" + card.tag() + "]");
                try {
                    map.show(overlay);
                } catch (Exception refused) {
                    FactionMod.LOGGER.warn("JourneyMap did not accept a claim overlay", refused);
                    return;
                }
            }
        }
    }
}
