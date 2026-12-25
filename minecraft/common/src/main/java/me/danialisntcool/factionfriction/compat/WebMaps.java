package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.core.claim.Outlines;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

final class WebMaps implements Compat.ServerHook {
    static final int CHUNK = 16;
    static final double PLACE_RADIUS = 6;

    record Claim(String id, String name, String detail, int color, int height, List<Outlines.Plot> plots) {}

    record Place(String id, String name, String detail, int color, Site site) {}

    record Layer<T>(String title, List<T> items) {}

    interface Painter {
        Object session();

        boolean wanted(Rules rules);

        void paint(ServerLevel level, Layer<Claim> claims, Layer<Place> places);

        default void stopped() {}
    }

    private final List<Painter> painters = new ArrayList<>();
    private final Map<Painter, Object> painted = new IdentityHashMap<>();
    private MinecraftServer minecraft;

    void add(Painter painter) {
        painters.add(painter);
    }

    @Override
    public void started(MinecraftServer server) {
        minecraft = server;
        painted.clear();
    }

    @Override
    public void stopped() {
        painters.forEach(Painter::stopped);
        painted.clear();
        minecraft = null;
    }

    private static List<Object> fingerprint(FactionServer server) {
        var looks = new ArrayList<Object>();
        for (Faction faction : server.realm.factions.values()) {
            looks.add(Arrays.asList(faction.id, faction.name, faction.color, faction.table, faction.members.size()));
        }
        server.realm.sieges.values().forEach(siege -> looks.add(siege.id));
        looks.add(server.realm.claims.revision());
        return looks;
    }

    @Override
    public void second(FactionServer server) {
        List<Object> looks = painters.isEmpty() ? null : fingerprint(server);
        for (Painter painter : List.copyOf(painters)) {
            try {
                Object session = painter.session();
                boolean wanted = painter.wanted(server.rules);
                Object now = Arrays.asList(session == null ? null : System.identityHashCode(session), wanted, looks);
                if (session == null || now.equals(painted.get(painter))) {
                    continue;
                }
                for (ServerLevel level : minecraft.getAllLevels()) {
                    String world = Mc.dimension(level);
                    painter.paint(level, new Layer<>(text("claims"), wanted ? claims(server, world) : List.of()),
                        new Layer<>(text("places"), wanted ? places(server, world) : List.of()));
                }
                painted.put(painter, now);
            } catch (RuntimeException | LinkageError changed) {
                painters.remove(painter);
                FactionMod.LOGGER.warn("Claims can no longer be shown by {}", painter.getClass().getSimpleName(), changed);
            }
        }
    }

    private static String text(String key, Object... args) {
        return Component.translatable("factionfriction.webmap." + key, args).getString();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static List<Claim> claims(FactionServer server, String world) {
        var claims = new ArrayList<Claim>();
        for (Faction faction : server.realm.factions.values()) {
            var plots = Outlines.trace(server.realm.claims.land(faction.id), world);
            if (!plots.isEmpty()) {
                String name = escape(faction.name + " [" + faction.tag + "]");
                claims.add(new Claim(faction.id.toString(), name, "<b>" + name + "</b><br>"
                    + escape(text("land", server.realm.claims.count(faction.id))) + "<br>" + escape(text("members", faction.members.size())),
                    faction.color, faction.table != null ? faction.table.y() : 64, plots));
            }
        }
        return claims;
    }

    private static List<Place> places(FactionServer server, String world) {
        var places = new ArrayList<Place>();
        for (Faction faction : server.realm.factions.values()) {
            if (faction.table != null && faction.table.world().equals(world)) {
                places.add(place("table_" + faction.id, faction.name, faction.color, faction.table));
            }
        }
        for (var siege : server.realm.sieges.values()) {
            Faction attacker = server.realm.faction(siege.attacker);
            Faction defender = server.realm.faction(siege.defender);
            if (siege.camp.world().equals(world) && attacker != null && defender != null) {
                places.add(place("siege_" + siege.id, text("siege", attacker.name, defender.name), attacker.color, siege.camp));
            }
        }
        return places;
    }

    private static Place place(String id, String rawName, int color, Site site) {
        String name = escape(rawName);
        return new Place(id, name, "<b>" + name + "</b><br>X " + site.x() + "  Z " + site.z(), color, site);
    }
}
