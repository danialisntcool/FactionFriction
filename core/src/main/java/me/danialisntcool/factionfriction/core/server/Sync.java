package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.claim.Claim;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.war.Siege;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Sync {
    private static final int SIDE = 1 << ChunkRef.REGION_SHIFT;

    private final FactionServer server;
    private final Set<ChunkRef> dirtyRegions = new HashSet<>();
    private final Set<UUID> dirtySelves = new HashSet<>();
    private final Set<UUID> dirtyCards = new HashSet<>();
    private boolean dirtySieges;
    private boolean dirtyLog;

    Sync(FactionServer server) {
        this.server = server;
    }

    private void broadcast(ToClient message) {
        byte[] payload = ToClient.encode(message);
        server.port.online().forEach(actor -> server.port.send(actor.account(), payload));
    }

    private void send(UUID account, ToClient message) {
        server.port.send(account, ToClient.encode(message));
    }

    public void notice(UUID account, String key, Tone tone, Object... args) {
        send(account, new ToClient.Notice(key, tone, Arrays.stream(args).map(String::valueOf).toList()));
    }

    public boolean deny(Actor actor, String key, Object... args) {
        notice(actor.account(), key, Tone.BAD, args);
        return false;
    }

    public void open(UUID account, ToClient.Page page) {
        send(account, new ToClient.Open(page));
    }

    private ToClient.RuleSet ruleSet(Actor actor) {
        return new ToClient.RuleSet(server.rules.snapshot().entrySet().stream()
            .map(entry -> new ToClient.Setting(entry.getKey(), entry.getValue())).toList(), actor.operator());
    }

    void rules() {
        server.port.online().forEach(actor -> send(actor.account(), ruleSet(actor)));
    }

    void welcome(Actor actor) {
        send(actor.account(), ruleSet(actor));
        server.realm.factions.values().forEach(faction -> send(actor.account(), view(faction)));
        send(actor.account(), new ToClient.Identities(true, server.port.online().stream().map(this::identityView).toList()));
        self(actor);
        land(actor);
        sieges(actor);
        send(actor.account(), new ToClient.SiegeLog(List.copyOf(server.realm.log)));
    }

    private ToClient.Card view(Faction faction) {
        var founder = faction.members.get(faction.founder);
        return new ToClient.Card(faction.id, faction.name, faction.tag, faction.motto, faction.color, FlagArt.encode(faction.flag),
            founder == null ? "" : founder.name, faction.members.size(), server.realm.claims.count(faction.id), faction.wins,
            faction.losses, faction.createdAt, faction.table);
    }

    private ToClient.Identity identityView(Actor actor) {
        Faction faction = server.realm.factionOf(actor.persona());
        Rank rank = faction == null ? null : faction.rankOf(actor.persona());
        return new ToClient.Identity(actor.account(), faction == null ? null : faction.id, rank == null ? "" : rank.name,
            rank == null ? 0 : rank.color);
    }

    void card(Faction faction) {
        dirtyCards.add(faction.id);
    }

    void gone(UUID faction) {
        dirtyCards.remove(faction);
        dirtySelves.remove(faction);
        broadcast(new ToClient.Gone(faction));
    }

    void identity(Actor actor) {
        broadcast(new ToClient.Identities(false, List.of(identityView(actor))));
    }

    void markSelf(UUID faction) {
        dirtySelves.add(faction);
    }

    void markChunk(ChunkRef chunk) {
        dirtyRegions.add(new ChunkRef(chunk.world(), chunk.x() >> ChunkRef.REGION_SHIFT, chunk.z() >> ChunkRef.REGION_SHIFT));
    }

    void markSieges() {
        dirtySieges = true;
    }

    void markLog() {
        dirtyLog = true;
    }

    public void self(Actor actor) {
        var realm = server.realm;
        Faction faction = realm.factionOf(actor.persona());
        var invites = server.membership.invites(actor.persona());
        if (faction == null) {
            send(actor.account(), new ToClient.Self(null, actor.persona(), List.of(), List.of(), List.of(), invites, 0, 0, 0, 0, 0));
            return;
        }
        var present = new HashSet<UUID>();
        server.port.online().forEach(other -> present.add(other.persona()));
        var members = faction.members.values().stream().map(member -> new ToClient.MemberView(member.persona, member.account,
            member.name, faction.rankOf(member.persona).id, present.contains(member.persona), member.joinedAt, member.lastSeen)).toList();
        var ranks = faction.orderedRanks().stream().map(rank -> new ToClient.RankView(rank.id, rank.kind, rank.name, rank.color,
            rank.weight, rank.permissions)).toList();
        var stances = new ArrayList<ToClient.StanceView>();
        for (Faction other : realm.factions.values()) {
            if (other != faction) {
                var stance = Diplomacy.stance(faction, other);
                if (stance != ToClient.Stance.NEUTRAL) {
                    stances.add(new ToClient.StanceView(other.id, stance));
                }
            }
        }
        long shield = Math.max(0, (faction.shieldUntil - server.port.now()) / 1000);
        send(actor.account(), new ToClient.Self(faction.id, actor.persona(), members, ranks, stances, invites,
            realm.claims.count(faction.id), server.territory.claimLimit(faction), realm.claims.forcedCount(faction.id),
            server.territory.forceLimit(faction), shield));
    }

    private boolean visible(UUID viewer, UUID owner) {
        return switch (server.rules.visibility.get()) {
            case EVERYONE -> true;
            case ALLIES -> owner.equals(viewer) || server.realm.allied(viewer, owner);
            case OWN -> owner.equals(viewer);
        };
    }

    private ToClient.Region region(ChunkRef key, UUID viewer) {
        var owners = new LinkedHashMap<UUID, Integer>();
        var cells = new ArrayList<ToClient.ClaimCell>();
        for (int dz = 0; dz < SIDE; dz++) {
            for (int dx = 0; dx < SIDE; dx++) {
                Claim claim = server.realm.claims.at(key.world(), key.x() * SIDE + dx, key.z() * SIDE + dz);
                if (claim != null && visible(viewer, claim.faction())) {
                    int owner = owners.computeIfAbsent(claim.faction(), id -> owners.size());
                    cells.add(new ToClient.ClaimCell(dz * SIDE + dx, owner, claim.forced()));
                }
            }
        }
        return new ToClient.Region(key.world(), key.x(), key.z(), List.copyOf(owners.keySet()), cells);
    }

    void land(Actor actor) {
        send(actor.account(), new ToClient.ClearLand());
        UUID viewer = server.realm.factionId(actor.persona());
        var regions = new HashSet<ChunkRef>();
        server.realm.claims.forEach((chunk, claim) -> regions.add(
            new ChunkRef(chunk.world(), chunk.x() >> ChunkRef.REGION_SHIFT, chunk.z() >> ChunkRef.REGION_SHIFT)));
        regions.forEach(key -> send(actor.account(), region(key, viewer)));
    }

    void resendLand() {
        server.port.online().forEach(this::land);
    }

    public void sieges(Actor actor) {
        UUID viewer = server.realm.factionId(actor.persona());
        long now = server.port.ticks();
        var views = new ArrayList<ToClient.SiegeView>();
        for (Siege siege : server.realm.sieges.values()) {
            boolean participant = server.conflict.side(siege, viewer) != null;
            if (!participant && !server.rules.broadcast.get()) {
                continue;
            }
            boolean preparing = now < siege.startsAt;
            long remaining = Math.max(0, ((preparing ? siege.startsAt : siege.endsAt) - now + 19) / 20);
            views.add(new ToClient.SiegeView(siege.id, siege.camp, siege.target, siege.attacker, siege.defender, preparing,
                (int) remaining, siege.attackScore, siege.defenseScore, siege.goal, siege.breachRadius, siege.combatRadius,
                siege.campHealth, siege.campStrength, siege.hold, siege.holdSeconds, participant));
        }
        send(actor.account(), new ToClient.SiegeBoard(views));
    }

    public void flush() {
        if (!dirtyCards.isEmpty()) {
            var cards = List.copyOf(dirtyCards);
            dirtyCards.clear();
            cards.stream().map(server.realm::faction).filter(java.util.Objects::nonNull).forEach(faction -> broadcast(view(faction)));
        }
        if (!dirtyRegions.isEmpty()) {
            var regions = List.copyOf(dirtyRegions);
            dirtyRegions.clear();
            Map<UUID, List<byte[]>> prepared = new LinkedHashMap<>();
            for (Actor actor : server.port.online()) {
                UUID viewer = server.realm.factionId(actor.persona());
                UUID group = viewer == null ? new UUID(0, 0) : viewer;
                prepared.computeIfAbsent(group, key -> regions.stream().map(region -> ToClient.encode(region(region, viewer))).toList())
                    .forEach(payload -> server.port.send(actor.account(), payload));
            }
        }
        if (!dirtySelves.isEmpty()) {
            var selves = Set.copyOf(dirtySelves);
            dirtySelves.clear();
            for (Actor actor : server.port.online()) {
                UUID faction = server.realm.factionId(actor.persona());
                if (faction != null && selves.contains(faction)) {
                    self(actor);
                }
            }
        }
        if (dirtySieges) {
            dirtySieges = false;
            server.port.online().forEach(this::sieges);
        }
        if (dirtyLog) {
            dirtyLog = false;
            broadcast(new ToClient.SiegeLog(List.copyOf(server.realm.log)));
        }
    }
}
