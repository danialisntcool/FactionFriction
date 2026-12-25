package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.core.claim.Outlines;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.server.level.ServerLevel;
import net.pl3x.map.core.Pl3xMap;
import net.pl3x.map.core.markers.Point;
import net.pl3x.map.core.markers.layer.Layer;
import net.pl3x.map.core.markers.layer.SimpleLayer;
import net.pl3x.map.core.markers.marker.Marker;
import net.pl3x.map.core.markers.marker.Polyline;
import net.pl3x.map.core.markers.option.Options;
import net.pl3x.map.core.registry.Registry;

import java.util.ArrayList;
import java.util.List;

final class Pl3xMapLink implements WebMaps.Painter {
    private static final String CLAIMS = "factionfriction_claims";
    private static final String PLACES = "factionfriction_places";
    private static final int UPDATE_SECONDS = 5;

    @Override
    public Object session() {
        try {
            Pl3xMap map = Pl3xMap.api();
            return map != null && map.isEnabled() ? map : null;
        } catch (IllegalStateException starting) {
            return null;
        }
    }

    @Override
    public boolean wanted(Rules rules) {
        return rules.pl3xMap.get();
    }

    @Override
    public void paint(ServerLevel level, WebMaps.Layer<WebMaps.Claim> claims, WebMaps.Layer<WebMaps.Place> places) {
        var world = Pl3xMap.api().getWorldRegistry().get(Mc.dimension(level));
        if (world == null || !world.isEnabled()) {
            return;
        }
        var land = new ArrayList<Marker<?>>();
        for (WebMaps.Claim claim : claims.items()) {
            for (int i = 0; i < claim.plots().size(); i++) {
                Outlines.Plot plot = claim.plots().get(i);
                String key = claim.id() + "_" + i;
                var lines = new ArrayList<Polyline>();
                lines.add(line(key + "_edge", plot.edge()));
                plot.holes().forEach(hole -> lines.add(line(key + "_hole" + lines.size(), hole)));
                land.add(Marker.polygon(key, lines).setOptions(look(claim.color(), 0x40, claim.name(), claim.detail())));
            }
        }
        var points = new ArrayList<Marker<?>>();
        for (WebMaps.Place place : places.items()) {
            points.add(Marker.circle(place.id(), place.site().x() + 0.5, place.site().z() + 0.5, WebMaps.PLACE_RADIUS)
                .setOptions(look(place.color(), 0xE6, place.name(), place.detail())));
        }
        publish(world.getLayerRegistry(), CLAIMS, claims.title(), land);
        publish(world.getLayerRegistry(), PLACES, places.title(), points);
    }

    private static Options look(int color, int fill, String name, String detail) {
        return Options.builder().strokeColor(0xE6000000 | color).strokeWeight(2).fillColor(fill << 24 | color)
            .tooltipContent(name).tooltipSticky(true).popupContent(detail).build();
    }

    private static Polyline line(String key, List<Outlines.Corner> corners) {
        return Marker.polyline(key, corners.stream().map(corner -> Point.of(corner.x() * WebMaps.CHUNK, corner.z() * WebMaps.CHUNK)).toList());
    }

    private static void publish(Registry<Layer> layers, String key, String title, List<Marker<?>> markers) {
        if (layers.has(key)) {
            layers.unregister(key);
        }
        if (!markers.isEmpty()) {
            var layer = new SimpleLayer(key, () -> title);
            layer.setUpdateInterval(UPDATE_SECONDS);
            markers.forEach(layer::addMarker);
            layers.register(layer);
        }
    }
}
