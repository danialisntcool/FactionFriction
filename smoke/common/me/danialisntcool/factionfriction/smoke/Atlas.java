package me.danialisntcool.factionfriction.smoke;

import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.markers.ShapeMarker;
import me.danialisntcool.factionfriction.Platform;
import net.pl3x.map.core.Pl3xMap;
import org.dynmap.DynmapCommonAPI;
import org.dynmap.DynmapCommonAPIListener;
import xyz.jpenilla.squaremap.api.Key;
import xyz.jpenilla.squaremap.api.SquaremapProvider;
import xyz.jpenilla.squaremap.api.WorldIdentifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

final class Atlas {
    private static final String LAYER = "factionfriction_claims";
    private static final Map<String, Predicate<Trial>> MAPS = new LinkedHashMap<>();

    static {
        if (Files.exists(Path.of("bluemap", "minecraft-client-26.2.jar"))) {
            MAPS.put("bluemap", trial -> BlueMarkers.shown(trial));
        }
        MAPS.put("squaremap", trial -> SquareMarkers.shown(trial));
        MAPS.put("pl3xmap", trial -> Pl3xMarkers.shown(trial));
        MAPS.put("dynmap", trial -> DynMarkers.shown(trial));
        MAPS.keySet().removeIf(mod -> !Platform.get().loaded(mod));
    }

    private static boolean shown(String mod, Trial trial) {
        try {
            return MAPS.get(mod).test(trial);
        } catch (IllegalStateException starting) {
            return false;
        }
    }

    static boolean ready(Trial trial) {
        return MAPS.keySet().stream().allMatch(mod -> shown(mod, trial));
    }

    static void check(Trial trial) {
        MAPS.keySet().forEach(mod -> Smoke.check(mod + ".claim", shown(mod, trial)));
    }

    private static final class BlueMarkers {
        private static boolean shown(Trial trial) {
            var world = BlueMapAPI.getInstance().flatMap(api -> api.getWorld(trial.level())).orElse(null);
            if (world == null) {
                return false;
            }
            ShapeMarker claim = world.getMaps().stream().map(map -> map.getMarkerSets().get(LAYER)).filter(java.util.Objects::nonNull)
                .map(layer -> (ShapeMarker) layer.get(trial.faction() + "_0")).findFirst().orElse(null);
            return claim != null && claim.getShape().getMin().getX() == 0 && claim.getShape().getMax().getX() == 16
                && claim.getShape().getMin().getY() == 0 && claim.getShape().getMax().getY() == 16 && claim.getLabel().startsWith("Smoke Signal");
        }
    }

    private static final class SquareMarkers {
        private static boolean shown(Trial trial) {
            var world = SquaremapProvider.get().getWorldIfEnabled(WorldIdentifier.parse("minecraft:overworld")).orElse(null);
            return world != null && world.layerRegistry().hasEntry(Key.of(LAYER)) && world.layerRegistry().get(Key.of(LAYER)).getMarkers().size() == 1;
        }
    }

    private static final class Pl3xMarkers {
        private static boolean shown(Trial trial) {
            var world = Pl3xMap.api().getWorldRegistry().get("minecraft:overworld");
            return world != null && world.getLayerRegistry().has(LAYER) && world.getLayerRegistry().get(LAYER).getMarkers().size() == 1;
        }
    }

    private static final class DynMarkers extends DynmapCommonAPIListener {
        private static DynmapCommonAPI dynmap;

        static {
            DynmapCommonAPIListener.register(new DynMarkers());
        }

        @Override
        public void apiEnabled(DynmapCommonAPI api) {
            dynmap = api;
        }

        private static boolean shown(Trial trial) {
            var layer = dynmap == null || !dynmap.markerAPIInitialized() ? null : dynmap.getMarkerAPI().getMarkerSet(LAYER);
            return layer != null && layer.getAreaMarkers().size() == 1 && layer.getAreaMarkers().iterator().next().getCornerCount() == 4;
        }
    }

    private Atlas() {}
}
