package me.danialisntcool.factionfriction.core.claim;

import me.danialisntcool.factionfriction.core.model.ChunkRef;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class ClaimBook {
    private final Map<String, Map<Long, Claim>> worlds = new HashMap<>();
    private final Map<UUID, Set<ChunkRef>> byFaction = new HashMap<>();
    private final Map<UUID, Integer> forced = new HashMap<>();
    private long revision;

    public long revision() {
        return revision;
    }

    public Claim at(ChunkRef chunk) {
        return at(chunk.world(), chunk.x(), chunk.z());
    }

    public Claim at(String world, int x, int z) {
        var claims = worlds.get(world);
        return claims == null ? null : claims.get(ChunkRef.pack(x, z));
    }

    public UUID owner(ChunkRef chunk) {
        Claim claim = at(chunk);
        return claim == null ? null : claim.faction();
    }

    public Claim put(ChunkRef chunk, Claim claim) {
        Claim previous = claim == null
            ? worlds.getOrDefault(chunk.world(), Map.of()).isEmpty() ? null : worlds.get(chunk.world()).remove(chunk.packed())
            : worlds.computeIfAbsent(chunk.world(), key -> new HashMap<>()).put(chunk.packed(), claim);
        if (java.util.Objects.equals(previous, claim)) {
            return previous;
        }
        if (previous != null) {
            Set<ChunkRef> land = byFaction.get(previous.faction());
            land.remove(chunk);
            if (land.isEmpty()) {
                byFaction.remove(previous.faction());
            }
            if (previous.forced()) {
                forced.merge(previous.faction(), -1, Integer::sum);
            }
        }
        if (claim != null) {
            byFaction.computeIfAbsent(claim.faction(), key -> new HashSet<>()).add(chunk);
            if (claim.forced()) {
                forced.merge(claim.faction(), 1, Integer::sum);
            }
        }
        revision++;
        return previous;
    }

    public Set<ChunkRef> land(UUID faction) {
        return Collections.unmodifiableSet(byFaction.getOrDefault(faction, Set.of()));
    }

    public int count(UUID faction) {
        return byFaction.getOrDefault(faction, Set.of()).size();
    }

    public int forcedCount(UUID faction) {
        return forced.getOrDefault(faction, 0);
    }

    public List<ChunkRef> forcedLand(UUID faction) {
        return land(faction).stream().filter(chunk -> at(chunk).forced()).toList();
    }

    public void forEach(BiConsumer<ChunkRef, Claim> visitor) {
        worlds.forEach((world, claims) -> claims.forEach((packed, claim) ->
            visitor.accept(new ChunkRef(world, ChunkRef.unpackX(packed), ChunkRef.unpackZ(packed)), claim)));
    }

    public Set<String> worldNames() {
        return worlds.keySet();
    }

    public Map<Long, Claim> world(String world) {
        return Collections.unmodifiableMap(worlds.getOrDefault(world, Map.of()));
    }

    public boolean touches(ChunkRef chunk, UUID faction) {
        return faction.equals(owner(chunk.offset(1, 0))) || faction.equals(owner(chunk.offset(-1, 0)))
            || faction.equals(owner(chunk.offset(0, 1))) || faction.equals(owner(chunk.offset(0, -1)));
    }

    public boolean foreignWithin(ChunkRef chunk, UUID faction, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                UUID owner = owner(chunk.offset(dx, dz));
                if (owner != null && !owner.equals(faction)) {
                    return true;
                }
            }
        }
        return false;
    }
}
