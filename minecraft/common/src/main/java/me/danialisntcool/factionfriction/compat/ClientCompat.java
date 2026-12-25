package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.net.ToClient;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ClientCompat {
    interface MapLink {
        void changed(String world, Set<Long> regions);

        default void tick() {}
    }

    private static final List<MapLink> maps = new ArrayList<>();
    private static List<ToClient.SiegeView> shownSieges = List.of();
    private static boolean broken;

    public static void start() {
        Compat.clientFriends(ClientCompat::friends);
        attach("xaeroworldmap", () -> maps.add(new XaeroMapLink()));
        attach("xaerominimap", () -> maps.add(XaeroMinimapLink::refresh));
        attach("journeymap", () -> maps.add(JourneyMapLink.live()));
        attach("voxelmap", () -> maps.add(new VoxelMapLink()));
        FactionClient.state().land.listen(ClientCompat::changed);
    }

    private static void attach(String mod, Runnable link) {
        if (Platform.get().loaded(mod)) {
            Compat.install(mod, link);
            if (!mod.equals("xaeroworldmap")) {
                Minimaps.add(mod);
            }
        }
    }

    private static void changed(String world, Set<Long> regions) {
        for (MapLink map : List.copyOf(maps)) {
            guard(map, () -> map.changed(world, regions));
        }
    }

    private static void guard(MapLink map, Runnable task) {
        try {
            task.run();
        } catch (LinkageError | RuntimeException changed) {
            maps.remove(map);
            if (!broken) {
                broken = true;
                FactionMod.LOGGER.warn("A map integration was turned off", changed);
            }
        }
    }

    public static void tick() {
        var sieges = FactionClient.state().sieges();
        if (sieges != shownSieges) {
            Map<String, Set<Long>> affected = new HashMap<>();
            for (var list : List.of(shownSieges, sieges)) {
                for (ToClient.SiegeView siege : list) {
                    for (ChunkRef chunk : List.of(siege.target(), siege.camp().chunk())) {
                        affected.computeIfAbsent(chunk.world(), key -> new HashSet<>())
                            .add(ChunkRef.pack(chunk.x() >> ChunkRef.REGION_SHIFT, chunk.z() >> ChunkRef.REGION_SHIFT));
                    }
                }
            }
            boolean moved = !places(shownSieges).equals(places(sieges));
            shownSieges = sieges;
            if (moved) {
                affected.forEach(ClientCompat::changed);
            }
        }
        for (MapLink map : List.copyOf(maps)) {
            guard(map, map::tick);
        }
    }

    private static Set<Object> places(List<ToClient.SiegeView> sieges) {
        var places = new HashSet<>();
        sieges.forEach(siege -> places.add(List.of(siege.camp(), siege.target())));
        return places;
    }

    private static Player driver(Entity entity) {
        return entity instanceof Player player ? player : entity.getControllingPassenger() instanceof Player player ? player : null;
    }

    private static boolean friends(Entity first, Entity second) {
        var state = FactionClient.state();
        Player a = driver(first);
        Player b = driver(second);
        if (state == null || a == null || b == null || !state.rules.friendlyServants.get()) {
            return false;
        }
        var left = state.identity(a.getUUID());
        var right = state.identity(b.getUUID());
        if (left == null || right == null || left.faction() == null || right.faction() == null) {
            return false;
        }
        return left.faction().equals(right.faction()) || left.faction().equals(state.self().faction())
            && state.stance(right.faction()) == ToClient.Stance.ALLIED;
    }

    private ClientCompat() {}
}
