package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import xaero.common.XaeroMinimapSession;
import xaero.common.minimap.highlight.ChunkHighlighter;
import xaero.common.minimap.highlight.HighlighterRegistry;
import xaero.hud.minimap.info.render.compile.InfoDisplayCompiler;

import java.util.Set;

public final class XaeroMinimapLink {
    public static void register(HighlighterRegistry registry) {
        registry.register(new Claims());
    }

    static void refresh(String world, Set<Long> regions) {
        var session = XaeroMinimapSession.getCurrentSession();
        var level = Minecraft.getInstance().level;
        if (session == null || level == null || !Mc.dimension(level).equals(world)) {
            return;
        }
        var handler = session.getMinimapProcessor().getMinimapWriter().getDimensionHighlightHandler();
        if (handler != null) {
            regions.forEach(region -> handler.requestRefresh(ChunkRef.unpackX(region), ChunkRef.unpackZ(region)));
        }
    }

    private static final class Claims extends ChunkHighlighter {
        Claims() {
            super(true);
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
        public void addChunkHighlightTooltips(InfoDisplayCompiler lines, ResourceKey<Level> dimension, int x, int y, int z) {
            Component label = MapTint.label(Mc.dimension(dimension), x, z);
            if (label != null) {
                lines.addLine(label);
            }
        }
    }

    private XaeroMinimapLink() {}
}
