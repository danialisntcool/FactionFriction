package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;
import me.danialisntcool.factionfriction.server.NameTags;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

final class MapTint {
    private static final int TARGET = 0xE0453A;
    private static final int CAMP = 0xF2A24C;
    private static final int NONE = -1;

    private static ClientState state() {
        return FactionClient.state();
    }

    private static int color(String world, int x, int z) {
        ClientState state = state();
        for (ToClient.SiegeView siege : state.sieges()) {
            if (siege.target().world().equals(world)) {
                if (siege.target().x() == x && siege.target().z() == z) {
                    return TARGET;
                }
                ChunkRef camp = siege.camp().chunk();
                if (camp.x() == x && camp.z() == z) {
                    return CAMP;
                }
            }
        }
        FactionCard card = state.card(state.land.owner(world, x, z));
        return card == null ? NONE : card.color();
    }

    static boolean covers(String world, int x, int z) {
        return state() != null && state().prefs.xaero.get() && color(world, x, z) != NONE;
    }

    static int regionHash(String world, int x, int z) {
        ClientState state = state();
        if (state == null || !state.prefs.xaero.get()) {
            return 0;
        }
        int hash = state.land.regionHash(world, x, z);
        for (ToClient.SiegeView siege : state.sieges()) {
            for (ChunkRef chunk : List.of(siege.target(), siege.camp().chunk())) {
                if (chunk.world().equals(world) && chunk.x() >> ChunkRef.REGION_SHIFT == x && chunk.z() >> ChunkRef.REGION_SHIFT == z) {
                    hash = hash * 31 + chunk.hashCode() | 1;
                }
            }
        }
        return hash == 0 ? 0 : hash * 31 + state.prefs.claimOpacity.get() | 1;
    }

    static int[] xaeroColors(String world, int x, int z) {
        if (state() == null) {
            return null;
        }
        int color = color(world, x, z);
        if (color == NONE) {
            return null;
        }
        int fill = Math.max(12, state().prefs.claimOpacity.get() * 255 / 100);
        UUID owner = state().land.owner(world, x, z);
        int body = xaero(color, fill);
        int edge = xaero(color, 0xD8);
        return new int[] {body, same(world, x, z - 1, owner, color) ? body : edge, same(world, x + 1, z, owner, color) ? body : edge,
            same(world, x, z + 1, owner, color) ? body : edge, same(world, x - 1, z, owner, color) ? body : edge};
    }

    private static boolean same(String world, int x, int z, UUID owner, int color) {
        return owner != null && owner.equals(state().land.owner(world, x, z)) && color(world, x, z) == color;
    }

    private static int xaero(int rgb, int alpha) {
        return (rgb & 255) << 24 | (rgb >> 8 & 255) << 16 | (rgb >> 16 & 255) << 8 | alpha;
    }

    static Component label(String world, int x, int z) {
        ClientState state = state();
        FactionCard card = state == null ? null : state.card(state.land.owner(world, x, z));
        return card == null ? null : NameTags.faction(card.id().toString(), card.tag(), card.color())
            .append(Component.literal(" " + card.name()).withStyle(style -> style.withColor(card.color())));
    }

    static boolean allowed(LandAction action) {
        return state() != null && state().own() != null
            && state().can(action == LandAction.CLAIM || action == LandAction.UNCLAIM ? Permission.CLAIM : Permission.FORCE_LOAD);
    }

    static boolean useful(LandAction action, String world, List<Long> chunks) {
        UUID own = state().self().faction();
        return chunks.stream().anyMatch(packed -> {
            int x = ChunkRef.unpackX(packed);
            int z = ChunkRef.unpackZ(packed);
            UUID owner = state().land.owner(world, x, z);
            boolean forced = state().land.forced(world, x, z);
            return switch (action) {
                case CLAIM -> owner == null;
                case UNCLAIM -> own != null && own.equals(owner);
                case FORCE -> own != null && own.equals(owner) && !forced;
                case UNFORCE -> own != null && own.equals(owner) && forced;
            };
        });
    }

    static void send(LandAction action, String world, List<Long> chunks) {
        state().send(new ToServer.Land(action, world, chunks));
    }

    static int limit() {
        return state().rules.batch.get();
    }

    private MapTint() {}
}
