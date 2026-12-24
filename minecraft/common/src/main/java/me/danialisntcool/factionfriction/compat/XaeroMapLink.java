package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.WorldMapSession;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.MapTileSelection;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.highlight.ChunkHighlighter;
import xaero.map.highlight.HighlighterRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class XaeroMapLink {
    public static void register(HighlighterRegistry registry) {
        registry.register(new Claims());
    }

    static void refresh(String world, Set<Long> regions) {
        var session = WorldMapSession.getCurrentSession();
        if (session == null || session.getMapProcessor() == null || session.getMapProcessor().getMapWorld() == null) {
            return;
        }
        for (var dimension : session.getMapProcessor().getMapWorld().getDimensionsList()) {
            if (Mc.dimension(dimension.getDimId()).equals(world)) {
                regions.forEach(region -> dimension.getHighlightHandler()
                    .clearCachedHash(ChunkRef.unpackX(region), ChunkRef.unpackZ(region)));
            }
        }
    }

    public static void addOptions(IRightClickableElement map, List<RightClickOption> options, ResourceKey<Level> dimension,
                                  MapTileSelection selection) {
        if (selection == null || dimension == null) {
            return;
        }
        String world = Mc.dimension(dimension);
        var chunks = new ArrayList<Long>();
        long size = (long) (selection.getRight() - selection.getLeft() + 1) * (selection.getBottom() - selection.getTop() + 1);
        if (size > 4096) {
            return;
        }
        for (int x = selection.getLeft(); x <= selection.getRight(); x++) {
            for (int z = selection.getTop(); z <= selection.getBottom(); z++) {
                chunks.add(ChunkRef.pack(x, z));
            }
        }
        for (LandAction action : LandAction.values()) {
            if (MapTint.allowed(action) && MapTint.useful(action, world, chunks)) {
                options.add(new RightClickOption("factionfriction.map_action." + action.name().toLowerCase(Locale.ROOT), options.size(), map) {
                    @Override
                    public void onAction(Screen screen) {
                        MapTint.send(action, world, chunks);
                    }
                }.setActive(size <= MapTint.limit()));
            }
        }
    }

    private static final class Claims extends ChunkHighlighter {
        Claims() {
            super(true);
        }

        @Override
        public int calculateRegionHash(ResourceKey<Level> dimension, int x, int z) {
            return MapTint.regionHash(Mc.dimension(dimension), x, z);
        }

        @Override
        public boolean regionHasHighlights(ResourceKey<Level> dimension, int x, int z) {
            return MapTint.regionHash(Mc.dimension(dimension), x, z) != 0;
        }

        @Override
        public boolean chunkIsHighlit(ResourceKey<Level> dimension, int x, int z) {
            return MapTint.covers(Mc.dimension(dimension), x, z);
        }

        @Override
        protected int[] getColors(ResourceKey<Level> dimension, int x, int z) {
            return MapTint.xaeroColors(Mc.dimension(dimension), x, z);
        }

        @Override
        public Component getChunkHighlightSubtleTooltip(ResourceKey<Level> dimension, int x, int z) {
            return MapTint.label(Mc.dimension(dimension), x, z);
        }

        @Override
        public Component getChunkHighlightBluntTooltip(ResourceKey<Level> dimension, int x, int z) {
            return null;
        }

        @Override
        public void addMinimapBlockHighlightTooltips(List<Component> lines, ResourceKey<Level> dimension, int x, int y, int z) {
            Component label = MapTint.label(Mc.dimension(dimension), x >> 4, z >> 4);
            if (label != null) {
                lines.add(label);
            }
        }
    }

    private XaeroMapLink() {}
}
