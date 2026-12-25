package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.core.claim.Outlines;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.server.level.ServerLevel;
import xyz.jpenilla.squaremap.api.Key;
import xyz.jpenilla.squaremap.api.LayerProvider;
import xyz.jpenilla.squaremap.api.Point;
import xyz.jpenilla.squaremap.api.Registry;
import xyz.jpenilla.squaremap.api.SimpleLayerProvider;
import xyz.jpenilla.squaremap.api.Squaremap;
import xyz.jpenilla.squaremap.api.SquaremapProvider;
import xyz.jpenilla.squaremap.api.WorldIdentifier;
import xyz.jpenilla.squaremap.api.marker.Marker;
import xyz.jpenilla.squaremap.api.marker.MarkerOptions;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SquaremapLink implements WebMaps.Painter {
    private static final Key CLAIMS = Key.of("factionfriction_claims");
    private static final Key PLACES = Key.of("factionfriction_places");

    @Override
    public Object session() {
        try {
            return SquaremapProvider.get();
        } catch (IllegalStateException starting) {
            return null;
        }
    }

    @Override
    public boolean wanted(Rules rules) {
        return rules.squaremap.get();
    }

    @Override
    public void paint(ServerLevel level, WebMaps.Layer<WebMaps.Claim> claims, WebMaps.Layer<WebMaps.Place> places) {
        Squaremap map = SquaremapProvider.get();
        var world = map.getWorldIfEnabled(WorldIdentifier.parse(Mc.dimension(level))).orElse(null);
        if (world == null) {
            return;
        }
        Map<Key, Marker> land = new HashMap<>();
        for (WebMaps.Claim claim : claims.items()) {
            for (int i = 0; i < claim.plots().size(); i++) {
                Outlines.Plot plot = claim.plots().get(i);
                land.put(Key.of(claim.id() + "_" + i), Marker.polygon(points(plot.edge()), plot.holes().stream().map(SquaremapLink::points).toList())
                    .markerOptions(look(claim.color(), claim.name(), claim.detail())));
            }
        }
        Map<Key, Marker> points = new HashMap<>();
        for (WebMaps.Place place : places.items()) {
            points.put(Key.of(place.id()), Marker.circle(Point.of(place.site().x() + 0.5, place.site().z() + 0.5), WebMaps.PLACE_RADIUS)
                .markerOptions(look(place.color(), place.name(), place.detail()).asBuilder().fillOpacity(0.9).build()));
        }
        publish(world.layerRegistry(), CLAIMS, claims.title(), land);
        publish(world.layerRegistry(), PLACES, places.title(), points);
    }

    private static MarkerOptions look(int color, String name, String detail) {
        return MarkerOptions.builder().strokeColor(new Color(color)).strokeWeight(2).strokeOpacity(0.9)
            .fillColor(new Color(color)).fillOpacity(0.25).hoverTooltip(name).clickTooltip(detail).build();
    }

    private static List<Point> points(List<Outlines.Corner> corners) {
        return corners.stream().map(corner -> Point.of(corner.x() * WebMaps.CHUNK, corner.z() * WebMaps.CHUNK)).toList();
    }

    private static void publish(Registry<LayerProvider> layers, Key key, String title, Map<Key, Marker> markers) {
        if (layers.hasEntry(key)) {
            layers.unregister(key);
        }
        if (!markers.isEmpty()) {
            var layer = SimpleLayerProvider.builder(title).showControls(true).defaultHidden(false).build();
            markers.forEach(layer::addMarker);
            layers.register(key, layer);
        }
    }
}
