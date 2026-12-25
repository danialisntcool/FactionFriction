package me.danialisntcool.factionfriction.compat;

import com.flowpowered.math.vector.Vector2d;
import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.markers.Marker;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.markers.POIMarker;
import de.bluecolored.bluemap.api.markers.ShapeMarker;
import de.bluecolored.bluemap.api.math.Color;
import de.bluecolored.bluemap.api.math.Shape;
import me.danialisntcool.factionfriction.core.claim.Outlines;
import me.danialisntcool.factionfriction.core.config.Rules;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class BlueMapLink implements WebMaps.Painter {
    private static final String CLAIMS = "factionfriction_claims";
    private static final String PLACES = "factionfriction_places";

    @Override
    public Object session() {
        return BlueMapAPI.getInstance().orElse(null);
    }

    @Override
    public boolean wanted(Rules rules) {
        return rules.blueMap.get();
    }

    @Override
    public void paint(ServerLevel level, WebMaps.Layer<WebMaps.Claim> claims, WebMaps.Layer<WebMaps.Place> places) {
        var world = BlueMapAPI.getInstance().flatMap(api -> api.getWorld(level)).orElse(null);
        if (world == null) {
            return;
        }
        Map<String, Marker> land = new HashMap<>();
        for (WebMaps.Claim claim : claims.items()) {
            for (int i = 0; i < claim.plots().size(); i++) {
                Outlines.Plot plot = claim.plots().get(i);
                land.put(claim.id() + "_" + i, ShapeMarker.builder().label(claim.name()).detail(claim.detail())
                    .shape(shape(plot.edge()), claim.height()).holes(plot.holes().stream().map(BlueMapLink::shape).toArray(Shape[]::new))
                    .centerPosition().depthTestEnabled(false).listed(false).lineWidth(2)
                    .lineColor(new Color(claim.color(), 0.9f)).fillColor(new Color(claim.color(), 0.25f)).build());
            }
        }
        Map<String, Marker> points = new HashMap<>();
        for (WebMaps.Place place : places.items()) {
            points.put(place.id(), POIMarker.builder().label(place.name()).detail(place.detail())
                .position(place.site().x() + 0.5, place.site().y() + 1.0, place.site().z() + 0.5).build());
        }
        for (var map : world.getMaps()) {
            publish(map.getMarkerSets(), CLAIMS, claims.title(), land);
            publish(map.getMarkerSets(), PLACES, places.title(), points);
        }
    }

    private static Shape shape(List<Outlines.Corner> corners) {
        return new Shape(corners.stream().map(corner -> new Vector2d(corner.x() * WebMaps.CHUNK, corner.z() * WebMaps.CHUNK)).toList());
    }

    private static void publish(Map<String, MarkerSet> sets, String key, String title, Map<String, Marker> markers) {
        if (markers.isEmpty()) {
            sets.remove(key);
        } else {
            var layer = new MarkerSet(title);
            layer.getMarkers().putAll(markers);
            sets.put(key, layer);
        }
    }
}
