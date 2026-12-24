package me.danialisntcool.factionfriction.core.client;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.net.ToClient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class LandMap {
    public interface Listener {
        void landChanged(String world, Set<Long> regions);
    }

    private static final int SIDE = 1 << ChunkRef.REGION_SHIFT;
    private static final int MASK = SIDE - 1;

    private static final class Tile {
        final UUID[] owners = new UUID[SIDE * SIDE];
        final boolean[] forced = new boolean[SIDE * SIDE];
        int hash;
    }

    private final Map<String, Map<Long, Tile>> worlds = new HashMap<>();
    private final List<Listener> listeners = new ArrayList<>();
    private long revision;

    public void listen(Listener listener) {
        listeners.add(listener);
    }

    void apply(ToClient.Region region) {
        var tile = new Tile();
        for (ToClient.ClaimCell cell : region.cells()) {
            if (cell.index() < tile.owners.length && cell.owner() < region.owners().size()) {
                tile.owners[cell.index()] = region.owners().get(cell.owner());
                tile.forced[cell.index()] = cell.forced();
            }
        }
        tile.hash = region.cells().isEmpty() ? 0 : Arrays.hashCode(tile.owners) * 31 + Arrays.hashCode(tile.forced) | 1;
        long key = ChunkRef.pack(region.x(), region.z());
        var tiles = worlds.computeIfAbsent(region.world(), name -> new HashMap<>());
        if (region.cells().isEmpty()) {
            tiles.remove(key);
        } else {
            tiles.put(key, tile);
        }
        notify(region.world(), Set.of(key));
    }

    void clear() {
        var previous = new HashMap<String, Set<Long>>();
        worlds.forEach((world, tiles) -> previous.put(world, Set.copyOf(tiles.keySet())));
        worlds.clear();
        previous.forEach(this::notify);
    }

    void recolored(UUID faction) {
        var affected = new HashMap<String, Set<Long>>();
        worlds.forEach((world, tiles) -> tiles.forEach((key, tile) -> {
            if (Arrays.asList(tile.owners).contains(faction)) {
                tile.hash = tile.hash * 31 + 2 | 1;
                affected.computeIfAbsent(world, name -> new java.util.HashSet<>()).add(key);
            }
        }));
        affected.forEach(this::notify);
    }

    private void notify(String world, Set<Long> regions) {
        revision++;
        listeners.forEach(listener -> listener.landChanged(world, regions));
    }

    public long revision() {
        return revision;
    }

    private Tile tile(String world, int x, int z) {
        var tiles = worlds.get(world);
        return tiles == null ? null : tiles.get(ChunkRef.pack(x >> ChunkRef.REGION_SHIFT, z >> ChunkRef.REGION_SHIFT));
    }

    public UUID owner(String world, int x, int z) {
        Tile tile = tile(world, x, z);
        return tile == null ? null : tile.owners[(z & MASK) * SIDE + (x & MASK)];
    }

    public boolean forced(String world, int x, int z) {
        Tile tile = tile(world, x, z);
        return tile != null && tile.forced[(z & MASK) * SIDE + (x & MASK)];
    }

    public int regionHash(String world, int regionX, int regionZ) {
        Tile tile = tile(world, regionX << ChunkRef.REGION_SHIFT, regionZ << ChunkRef.REGION_SHIFT);
        return tile == null ? 0 : tile.hash;
    }

    public List<ChunkRef> land(String world, UUID faction) {
        var land = new ArrayList<ChunkRef>();
        worlds.getOrDefault(world, Map.of()).forEach((key, tile) -> {
            int baseX = ChunkRef.unpackX(key) << ChunkRef.REGION_SHIFT;
            int baseZ = ChunkRef.unpackZ(key) << ChunkRef.REGION_SHIFT;
            for (int i = 0; i < tile.owners.length; i++) {
                if (faction.equals(tile.owners[i])) {
                    land.add(new ChunkRef(world, baseX + (i & MASK), baseZ + (i >> ChunkRef.REGION_SHIFT)));
                }
            }
        });
        return land;
    }

    public Set<String> worldNames() {
        return Set.copyOf(worlds.keySet());
    }
}
