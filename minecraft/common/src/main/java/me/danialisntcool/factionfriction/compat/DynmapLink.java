package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.core.claim.Outlines;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.server.level.ServerLevel;
import org.dynmap.DynmapCommonAPI;
import org.dynmap.DynmapCommonAPIListener;
import org.dynmap.markers.MarkerAPI;
import org.dynmap.markers.MarkerSet;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class DynmapLink extends DynmapCommonAPIListener implements WebMaps.Painter {
    private static final String CLAIMS = "factionfriction_claims";
    private static final String PLACES = "factionfriction_places";

    private volatile DynmapCommonAPI dynmap;

    DynmapLink() {
        DynmapCommonAPIListener.register(this);
    }

    @Override
    public void apiEnabled(DynmapCommonAPI api) {
        dynmap = api;
    }

    @Override
    public void apiDisabled(DynmapCommonAPI api) {
        dynmap = null;
    }

    @Override
    public Object session() {
        DynmapCommonAPI api = dynmap;
        return api != null && api.markerAPIInitialized() ? api.getMarkerAPI() : null;
    }

    @Override
    public boolean wanted(Rules rules) {
        return rules.dynmap.get();
    }

    private static String name(ServerLevel level) {
        String dimension = Mc.dimension(level);
        return switch (dimension) {
            case "minecraft:overworld" -> level.getServer().getWorldData().getLevelName();
            case "minecraft:the_nether" -> "DIM-1";
            case "minecraft:the_end" -> "DIM1";
            default -> dimension.replace(':', '_');
        };
    }

    private static MarkerSet layer(MarkerAPI markers, String id, String title) {
        MarkerSet layer = markers.getMarkerSet(id);
        if (layer == null) {
            return markers.createMarkerSet(id, title, null, false);
        }
        layer.setMarkerSetLabel(title);
        return layer;
    }

    private static double[] along(List<Outlines.Corner> corners, boolean x, boolean close) {
        var line = new double[corners.size() + (close ? 1 : 0)];
        for (int i = 0; i < line.length; i++) {
            Outlines.Corner corner = corners.get(i % corners.size());
            line[i] = (x ? corner.x() : corner.z()) * WebMaps.CHUNK;
        }
        return line;
    }

    @Override
    public void paint(ServerLevel level, WebMaps.Layer<WebMaps.Claim> claims, WebMaps.Layer<WebMaps.Place> places) {
        DynmapCommonAPI api = dynmap;
        if (api == null) {
            return;
        }
        String world = name(level);
        MarkerSet land = layer(api.getMarkerAPI(), CLAIMS, claims.title());
        MarkerSet points = layer(api.getMarkerAPI(), PLACES, places.title());
        clear(land, world);
        clear(points, world);
        Set<String> used = new HashSet<>();
        for (WebMaps.Claim claim : claims.items()) {
            for (int i = 0; i < claim.plots().size(); i++) {
                Outlines.Plot plot = claim.plots().get(i);
                String id = world + "_" + claim.id() + "_" + i;
                var area = land.createAreaMarker(id, claim.name(), true, world, along(plot.edge(), true, false), along(plot.edge(), false, false), false);
                if (area == null || !used.add(id)) {
                    continue;
                }
                area.setDescription(claim.detail());
                area.setLineStyle(2, 0.9, claim.color());
                area.setFillStyle(plot.holes().isEmpty() ? 0.25 : 0.12, claim.color());
                for (int h = 0; h < plot.holes().size(); h++) {
                    var hole = plot.holes().get(h);
                    var height = new double[hole.size() + 1];
                    java.util.Arrays.fill(height, claim.height());
                    var line = land.createPolyLineMarker(id + "_" + h, claim.name(), true, world, along(hole, true, true), height, along(hole, false, true), false);
                    if (line != null) {
                        line.setLineStyle(2, 0.9, claim.color());
                    }
                }
            }
        }
        for (WebMaps.Place place : places.items()) {
            var site = place.site();
            var point = points.createMarker(world + "_" + place.id(), place.name(), true, world, site.x() + 0.5, site.y() + 1, site.z() + 0.5,
                api.getMarkerAPI().getMarkerIcon(place.id().startsWith("siege_") ? "tower" : "house"), false);
            if (point != null) {
                point.setDescription(place.detail());
            }
        }
    }

    private static void clear(MarkerSet layer, String world) {
        for (var markers : List.of(layer.getAreaMarkers(), layer.getPolyLineMarkers(), layer.getMarkers())) {
            for (var marker : List.copyOf(markers)) {
                if (world.equals(marker.getWorld())) {
                    marker.deleteMarker();
                }
            }
        }
    }
}
