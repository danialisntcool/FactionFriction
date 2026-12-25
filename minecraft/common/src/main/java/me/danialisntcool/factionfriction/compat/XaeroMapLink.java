package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.map.MapProcessor;
import xaero.map.WorldMapSession;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.MapTileSelection;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.highlight.ChunkHighlighter;
import xaero.map.highlight.HighlighterRegistry;
import xaero.map.region.MapRegion;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class XaeroMapLink implements ClientCompat.MapLink {
    private static final int LOADED = 2;
    private static final int UNLOADED = 0;
    private static final int STORED = 4;
    private static final int PATIENCE = 200;

    private final Map<Long, Integer> stale = new HashMap<>();
    private String staleWorld = "";

    public static void register(HighlighterRegistry registry) {
        registry.register(new Claims());
    }

    private static MapProcessor processor() {
        var session = WorldMapSession.getCurrentSession();
        var processor = session == null ? null : session.getMapProcessor();
        return processor == null || processor.getMapWorld() == null ? null : processor;
    }

    @Override
    public void changed(String world, Set<Long> regions) {
        MapProcessor processor = processor();
        if (processor == null) {
            return;
        }
        var affected = new HashSet<Long>();
        for (long region : regions) {
            int x = ChunkRef.unpackX(region);
            int z = ChunkRef.unpackZ(region);
            affected.addAll(List.of(region, ChunkRef.pack(x - 1, z), ChunkRef.pack(x + 1, z), ChunkRef.pack(x, z - 1), ChunkRef.pack(x, z + 1)));
        }
        for (var dimension : processor.getMapWorld().getDimensionsList()) {
            if (Mc.dimension(dimension.getDimId()).equals(world)) {
                affected.forEach(region -> dimension.getHighlightHandler().clearCachedHash(ChunkRef.unpackX(region), ChunkRef.unpackZ(region)));
            }
        }
        if (!world.equals(staleWorld)) {
            stale.clear();
            staleWorld = world;
        }
        affected.forEach(region -> stale.put(region, PATIENCE));
        tick();
    }

    @Override
    public void tick() {
        MapProcessor processor = stale.isEmpty() ? null : processor();
        var dimension = processor == null ? null : processor.getMapWorld().getCurrentDimension();
        if (dimension == null || !Mc.dimension(dimension.getDimId()).equals(staleWorld)) {
            stale.clear();
            return;
        }
        stale.entrySet().removeIf(entry -> {
            MapRegion region = processor.getLeafMapRegion(processor.getCurrentCaveLayer(), ChunkRef.unpackX(entry.getKey()),
                ChunkRef.unpackZ(entry.getKey()), false);
            if (region == null || region.getLoadState() == UNLOADED || region.getHighlightsHash()
                == dimension.getHighlightHandler().getRegionHash(region.getRegionX(), region.getRegionZ())) {
                return true;
            }
            repaint(processor, region);
            entry.setValue(entry.getValue() - 1);
            return entry.getValue() <= 0;
        });
    }

    private static void repaint(MapProcessor processor, MapRegion region) {
        synchronized (region) {
            if (!region.canRequestReload_unsynced()) {
                return;
            }
            int state = region.getLoadState();
            if (state == STORED) {
                processor.getMapSaveLoad().requestLoad(region, "faction claims");
                processor.getMapSaveLoad().setNextToLoadByViewing(region);
            } else if (state == LOADED) {
                region.requestRefresh(processor);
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
}
