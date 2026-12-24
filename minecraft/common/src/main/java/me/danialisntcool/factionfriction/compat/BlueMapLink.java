package me.danialisntcool.factionfriction.compat;

import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.markers.POIMarker;
import de.bluecolored.bluemap.api.markers.ShapeMarker;
import de.bluecolored.bluemap.api.math.Color;
import de.bluecolored.bluemap.api.math.Shape;
import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.core.claim.Rectangles;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.server.MinecraftServer;

import java.util.Map;

final class BlueMapLink implements Compat.ServerHook {
    private static final String CLAIMS = "factionfriction_claims";
    private static final String PLACES = "factionfriction_places";
    private static final int INTERVAL = 5;

    private MinecraftServer minecraft;
    private Object published;
    private int waited;
    private boolean failed;

    @Override
    public void started(MinecraftServer server) {
        minecraft = server;
        published = null;
        failed = false;
    }

    private static Object fingerprint(FactionServer server) {
        var looks = new java.util.ArrayList<Object>();
        for (Faction faction : server.realm.factions.values()) {
            looks.add(java.util.Arrays.asList(faction.id, faction.name, faction.color, faction.table));
        }
        server.realm.sieges.values().forEach(siege -> looks.add(siege.id));
        looks.add(server.realm.claims.revision());
        looks.add(server.rules.blueMap.get());
        looks.add(BlueMapAPI.getInstance().map(System::identityHashCode).orElse(0));
        return looks;
    }

    @Override
    public void second(FactionServer server) {
        if (failed || ++waited < INTERVAL) {
            return;
        }
        waited = 0;
        try {
            var api = BlueMapAPI.getInstance().orElse(null);
            Object current = fingerprint(server);
            if (api == null || current.equals(published)) {
                return;
            }
            published = current;
            for (var level : minecraft.getAllLevels()) {
                var world = api.getWorld(level).orElse(null);
                if (world == null) {
                    continue;
                }
                String dimension = Mc.dimension(level);
                boolean shown = server.rules.blueMap.get();
                MarkerSet claims = shown ? claims(server, dimension) : new MarkerSet("");
                MarkerSet places = shown ? places(server, dimension) : new MarkerSet("");
                for (var map : world.getMaps()) {
                    publish(map.getMarkerSets(), CLAIMS, claims);
                    publish(map.getMarkerSets(), PLACES, places);
                }
            }
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            FactionMod.LOGGER.warn("BlueMap markers are unavailable", error);
        }
    }

    private static void publish(Map<String, MarkerSet> sets, String key, MarkerSet layer) {
        if (layer.getMarkers().isEmpty()) {
            sets.remove(key);
        } else {
            sets.put(key, layer);
        }
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static MarkerSet claims(FactionServer server, String dimension) {
        var layer = new MarkerSet("Faction claims");
        for (Faction faction : server.realm.factions.values()) {
            int index = 0;
            float height = faction.table != null ? faction.table.y() : 64;
            String name = escape(faction.name);
            for (var rect : Rectangles.merge(server.realm.claims.land(faction.id), dimension)) {
                layer.put(faction.id + "_" + index++, ShapeMarker.builder().label(name)
                    .detail(name + "<br>" + server.realm.claims.count(faction.id) + " chunks<br>" + faction.members.size() + " members")
                    .shape(Shape.createRect(rect.minX() * 16.0, rect.minZ() * 16.0, rect.endX() * 16.0, rect.endZ() * 16.0), height)
                    .depthTestEnabled(false).listed(false).lineWidth(2)
                    .lineColor(new Color(faction.color, 0.9f)).fillColor(new Color(faction.color, 0.25f)).build());
            }
        }
        return layer;
    }

    private static MarkerSet places(FactionServer server, String dimension) {
        var layer = new MarkerSet("Factions");
        for (Faction faction : server.realm.factions.values()) {
            if (faction.table != null && faction.table.world().equals(dimension)) {
                layer.put(faction.id.toString(), point(escape(faction.name), faction.table));
            }
        }
        for (Siege siege : server.realm.sieges.values()) {
            Faction attacker = server.realm.faction(siege.attacker);
            Faction defender = server.realm.faction(siege.defender);
            if (siege.camp.world().equals(dimension) && attacker != null && defender != null) {
                layer.put("siege_" + siege.id, point(escape(attacker.name + " besieging " + defender.name), siege.camp));
            }
        }
        return layer;
    }

    private static POIMarker point(String label, Site site) {
        return POIMarker.builder().label(label).detail(label + "<br>X " + site.x() + "  Z " + site.z())
            .position(site.x() + 0.5, site.y() + 1.0, site.z() + 0.5).build();
    }

    @Override
    public void stopped() {
        published = null;
    }
}
