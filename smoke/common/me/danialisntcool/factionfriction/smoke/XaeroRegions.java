package me.danialisntcool.factionfriction.smoke;

import xaero.map.WorldMapSession;

final class XaeroRegions {
    static boolean current() {
        var processor = WorldMapSession.getCurrentSession().getMapProcessor();
        var highlights = processor.getMapWorld().getCurrentDimension().getHighlightHandler();
        for (int x = -1; x <= 0; x++) {
            for (int z = -1; z <= 0; z++) {
                var region = processor.getLeafMapRegion(processor.getCurrentCaveLayer(), x, z, false);
                if (region != null && region.getHighlightsHash() != highlights.getRegionHash(x, z)) {
                    return false;
                }
            }
        }
        return true;
    }

    private XaeroRegions() {}
}
