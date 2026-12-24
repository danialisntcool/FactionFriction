package me.danialisntcool.factionfriction.smoke;

import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.markers.ShapeMarker;
import me.danialisntcool.factionfriction.Platform;

import java.nio.file.Files;
import java.nio.file.Path;

final class Atlas {
    private static boolean usable() {
        return Platform.get().loaded("bluemap") && Files.exists(Path.of("bluemap", "minecraft-client-26.2.jar"));
    }

    static boolean ready(Trial trial) {
        return !usable() || Markers.claim(trial) != null;
    }

    static void check(Trial trial) {
        if (usable()) {
            ShapeMarker claim = Markers.claim(trial);
            Smoke.check("bluemap.claim", claim != null && claim.getShape().getMin().getX() == 0 && claim.getShape().getMax().getX() == 16
                && claim.getShape().getMin().getY() == 0 && claim.getShape().getMax().getY() == 16 && claim.getLabel().startsWith("Smoke Signal"));
        }
    }

    private static final class Markers {
        private static ShapeMarker claim(Trial trial) {
            var world = BlueMapAPI.getInstance().flatMap(api -> api.getWorld(trial.level())).orElse(null);
            if (world == null) {
                return null;
            }
            return world.getMaps().stream().map(map -> map.getMarkerSets().get("factionfriction_claims")).filter(java.util.Objects::nonNull)
                .map(layer -> (ShapeMarker) layer.get(trial.faction() + "_0")).findFirst().orElse(null);
        }
    }

    private Atlas() {}
}
