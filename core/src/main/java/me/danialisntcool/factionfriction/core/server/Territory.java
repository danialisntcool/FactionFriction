package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.claim.Claim;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class Territory {
    private static final int WORLD_EDGE = 1_875_000;
    private static final long SECONDS_PER_HOUR = 3600;
    private static final long MINUTE = 60_000L;

    private final FactionServer server;

    Territory(FactionServer server) {
        this.server = server;
    }

    public int claimLimit(Faction faction) {
        var rules = server.rules;
        long limit = rules.claimBase.get() + (long) rules.claimPerMember.get() * faction.members.size()
            + rules.claimPerHour.get() * (faction.activeSeconds / SECONDS_PER_HOUR)
            + (faction.home() != null ? rules.claimTableBonus.get() : 0);
        return (int) Math.max(0, Math.min(limit, rules.claimMax.get()) + faction.bonusLand);
    }

    public int forceLimit(Faction faction) {
        var rules = server.rules;
        long limit = rules.forceBase.get() + (long) rules.forcePerMember.get() * faction.members.size();
        return (int) Math.min(limit, rules.forceMax.get());
    }

    public int change(Actor actor, LandAction action, String world, List<Long> chunks) {
        Faction faction = server.membership.require(actor,
            action == LandAction.CLAIM || action == LandAction.UNCLAIM ? Permission.CLAIM : Permission.FORCE_LOAD);
        if (faction == null) {
            return 0;
        }
        if (chunks.isEmpty() || chunks.size() > server.rules.batch.get()) {
            server.sync.deny(actor, "selection_limit", server.rules.batch.get());
            return 0;
        }
        if (action == LandAction.CLAIM && (!server.port.worldExists(world) || server.rules.blockedWorlds.get().contains(world))) {
            server.sync.deny(actor, "blocked_world");
            return 0;
        }
        var wanted = new LinkedHashSet<ChunkRef>();
        chunks.stream().map(packed -> new ChunkRef(world, ChunkRef.unpackX(packed), ChunkRef.unpackZ(packed)))
            .sorted(Comparator.comparingLong(chunk -> distance(chunk, actor.chunk()))).forEach(wanted::add);
        var outcome = switch (action) {
            case CLAIM -> claim(actor, faction, wanted);
            case UNCLAIM -> unclaim(faction, wanted);
            case FORCE -> force(faction, wanted, true);
            case UNFORCE -> force(faction, wanted, false);
        };
        String verb = action.name().toLowerCase(Locale.ROOT);
        if (outcome.done > 0) {
            server.realm.touch();
            server.sync.card(faction);
            server.sync.markSelf(faction.id);
            server.sync.notice(actor.account(), "land_" + verb, Tone.GOOD, outcome.done);
        }
        if (outcome.problem != null) {
            server.sync.deny(actor, outcome.problem, wanted.size() - outcome.done);
        }
        return outcome.done;
    }

    private static long distance(ChunkRef chunk, ChunkRef from) {
        long dx = (long) chunk.x() - from.x();
        long dz = (long) chunk.z() - from.z();
        return dx * dx + dz * dz;
    }

    private record Outcome(int done, String problem) {}

    private Outcome claim(Actor actor, Faction faction, Set<ChunkRef> wanted) {
        int done = 0;
        String problem = null;
        var waiting = new LinkedHashSet<>(wanted);
        waiting.removeIf(chunk -> faction.id.equals(server.realm.claims.owner(chunk)));
        boolean progress = true;
        while (progress && !waiting.isEmpty()) {
            progress = false;
            problem = null;
            for (var iterator = waiting.iterator(); iterator.hasNext(); ) {
                ChunkRef chunk = iterator.next();
                String reason = claimProblem(actor, faction, chunk);
                if (reason == null && !server.port.charge(actor.account(), server.rules.price.get(), 1)) {
                    reason = "claim_price";
                }
                if (reason != null) {
                    problem = problem == null ? reason : problem;
                    if (reason.equals("claim_limit") || reason.equals("claim_price")) {
                        return new Outcome(done, reason);
                    }
                    continue;
                }
                set(chunk, new Claim(faction.id, false));
                iterator.remove();
                done++;
                progress = true;
            }
            if (!server.rules.connected.get()) {
                break;
            }
        }
        return new Outcome(done, problem);
    }

    public String claimProblem(Actor actor, Faction faction, ChunkRef chunk) {
        var rules = server.rules;
        var claims = server.realm.claims;
        UUID owner = claims.owner(chunk);
        if (owner != null) {
            return owner.equals(faction.id) ? "claim_owned" : "claim_taken";
        }
        if (Math.abs((long) chunk.x()) > WORLD_EDGE || Math.abs((long) chunk.z()) > WORLD_EDGE) {
            return "blocked_world";
        }
        if (claims.count(faction.id) >= claimLimit(faction)) {
            return "claim_limit";
        }
        int reach = rules.reach.get();
        if (reach > 0 && !chunk.within(actor.chunk(), reach)) {
            return "claim_far";
        }
        if (rules.connected.get() && claims.count(faction.id) > 0 && !claims.touches(chunk, faction.id)) {
            return "claim_apart";
        }
        if (rules.buffer.get() > 0 && claims.foreignWithin(chunk, faction.id, rules.buffer.get())) {
            return "claim_buffer";
        }
        if (server.realm.sieges.values().stream().anyMatch(siege -> siege.inCombat(chunk))) {
            return "claim_siege";
        }
        return null;
    }

    private Outcome unclaim(Faction faction, Set<ChunkRef> wanted) {
        int done = 0;
        String problem = null;
        for (ChunkRef chunk : wanted) {
            if (!faction.id.equals(server.realm.claims.owner(chunk))) {
                continue;
            }
            if (server.realm.siegesOf(faction.id).stream().anyMatch(siege -> siege.inCombat(chunk))) {
                problem = "claim_siege";
                continue;
            }
            if (faction.home() != null && faction.home().chunk().equals(chunk)) {
                problem = "claim_table";
                continue;
            }
            set(chunk, null);
            done++;
        }
        return new Outcome(done, problem);
    }

    private Outcome force(Faction faction, Set<ChunkRef> wanted, boolean enabled) {
        int done = 0;
        int limit = forceLimit(faction);
        for (ChunkRef chunk : wanted) {
            Claim claim = server.realm.claims.at(chunk);
            if (claim == null || !claim.faction().equals(faction.id) || claim.forced() == enabled) {
                continue;
            }
            if (enabled && server.realm.claims.forcedCount(faction.id) >= limit) {
                return new Outcome(done, "force_limit");
            }
            set(chunk, claim.withForced(enabled));
            done++;
        }
        return new Outcome(done, null);
    }

    void set(ChunkRef chunk, Claim claim) {
        Claim previous = server.realm.claims.put(chunk, claim);
        boolean before = previous != null && previous.forced();
        boolean after = claim != null && claim.forced();
        if (before && !after) {
            server.port.force(chunk, false);
        } else if (after && shouldLoad(claim.faction())) {
            server.port.force(chunk, true);
        }
        server.realm.touch();
        server.sync.markChunk(chunk);
    }

    private boolean shouldLoad(UUID faction) {
        return server.rules.forceOffline.get() || server.active(faction);
    }

    void refreshForced(Faction faction) {
        boolean load = shouldLoad(faction.id);
        server.realm.claims.forcedLand(faction.id).forEach(chunk -> server.port.force(chunk, load));
    }

    public boolean release(Faction faction, ChunkRef chunk) {
        if (!faction.id.equals(server.realm.claims.owner(chunk))) {
            return false;
        }
        set(chunk, null);
        if (faction.table != null && faction.table.chunk().equals(chunk)) {
            faction.table = null;
        }
        server.sync.card(faction);
        server.sync.markSelf(faction.id);
        return true;
    }

    public Faction tableOwner(Site site) {
        return server.realm.factions.values().stream().filter(faction -> site.equals(faction.table)).findFirst().orElse(null);
    }

    public boolean canPlaceTable(Actor actor, Site site) {
        Faction faction = server.realm.factionOf(actor.persona());
        UUID owner = server.realm.claims.owner(site.chunk());
        if (faction == null) {
            String problem = settleProblem(actor, site);
            return problem == null || server.sync.deny(actor, problem);
        }
        if (faction.table != null) {
            return server.sync.deny(actor, "table_exists", faction.table.x(), faction.table.z());
        }
        if (!faction.permits(actor.persona(), Permission.EDIT_FACTION)) {
            return server.sync.deny(actor, "no_permission");
        }
        if (faction.id.equals(owner)) {
            return true;
        }
        String problem = owner != null ? "protected" : !faction.permits(actor.persona(), Permission.CLAIM) ? "no_permission"
            : claimProblem(actor, faction, site.chunk());
        return problem == null || server.sync.deny(actor, problem);
    }

    String settleProblem(Actor actor, Site site) {
        if (!server.port.worldExists(site.world()) || server.rules.blockedWorlds.get().contains(site.world())) {
            return "blocked_world";
        }
        if (server.realm.claims.owner(site.chunk()) != null) {
            return "claim_taken";
        }
        if (server.rules.buffer.get() > 0 && server.realm.claims.foreignWithin(site.chunk(), actor.persona(), server.rules.buffer.get())) {
            return "claim_buffer";
        }
        return server.realm.sieges.values().stream().anyMatch(siege -> siege.inCombat(site.chunk())) ? "claim_siege" : null;
    }

    void settle(Faction faction, Site site) {
        faction.table = site;
        faction.tableDamage = 0;
        set(site.chunk(), new Claim(faction.id, false));
    }

    public void useTable(Actor actor, Site site) {
        Faction owner = tableOwner(site);
        Faction own = server.realm.factionOf(actor.persona());
        if (owner != null) {
            if (owner == own) {
                server.sync.open(actor.account(), ToClient.Page.MENU);
            } else {
                server.sync.deny(actor, "table_foreign", owner.name);
            }
        } else if (own != null) {
            tablePlaced(actor, site);
            server.sync.open(actor.account(), ToClient.Page.MENU);
        } else {
            String problem = settleProblem(actor, site);
            if (problem != null) {
                server.sync.deny(actor, problem);
            } else {
                server.sync.settle(actor, site);
            }
        }
    }

    public void tablePlaced(Actor actor, Site site) {
        Faction faction = server.realm.factionOf(actor.persona());
        if (faction == null) {
            server.sync.notice(actor.account(), "table_ready", Tone.INFO);
            return;
        }
        if (faction.table != null || !faction.permits(actor.persona(), Permission.EDIT_FACTION)) {
            return;
        }
        if (server.realm.claims.owner(site.chunk()) == null && faction.permits(actor.persona(), Permission.CLAIM)) {
            change(actor, LandAction.CLAIM, site.world(), List.of(site.chunk().packed()));
        }
        if (faction.id.equals(server.realm.claims.owner(site.chunk()))) {
            stand(faction, site);
            server.tell(faction, "table_set", Tone.GOOD, site.x(), site.z());
        }
    }

    private void stand(Faction faction, Site site) {
        faction.table = site;
        faction.lastTable = null;
        faction.tableDamage = 0;
        refreshed(faction);
    }

    private void refreshed(Faction faction) {
        server.realm.touch();
        server.sync.card(faction);
        server.sync.markSelf(faction.id);
    }

    public void tableRemoved(Site site, int turn) {
        for (Faction faction : server.realm.factions.values()) {
            if (site.equals(faction.table)) {
                uproot(faction, site, turn);
            }
        }
    }

    void uproot(Faction faction, Site from, int turn) {
        faction.table = null;
        faction.lastTable = from;
        faction.lastTurn = turn;
        faction.tableBy = server.port.now() + server.rules.tableMinutes.get() * MINUTE;
        refreshed(faction);
        server.tell(faction, "table_moving", Tone.BAD, server.rules.tableMinutes.get());
    }

    void second() {
        for (Faction faction : List.copyOf(server.realm.factions.values())) {
            if (faction.lastTable != null && server.port.now() >= faction.tableBy) {
                bringBack(faction);
            }
        }
    }

    private void bringBack(Faction faction) {
        Site from = faction.lastTable;
        UUID owner = server.realm.claims.owner(from.chunk());
        Site spot = owner == null || owner.equals(faction.id) ? server.port.raiseTable(from, faction.lastTurn, false) : null;
        if (spot == null) {
            var nearest = server.realm.claims.land(faction.id).stream().min(Comparator
                .comparing((ChunkRef chunk) -> !chunk.world().equals(from.world())).thenComparingLong(chunk -> distance(chunk, from.chunk())));
            spot = nearest.map(chunk -> server.port.raiseTable(new Site(chunk.world(), chunk.centerX(), from.y(), chunk.centerZ()),
                faction.lastTurn, true)).orElse(null);
        }
        if (spot == null) {
            faction.lastTable = null;
            refreshed(faction);
            server.tell(faction, "table_lost", Tone.BAD);
            return;
        }
        if (server.realm.claims.owner(spot.chunk()) == null) {
            set(spot.chunk(), new Claim(faction.id, false));
        }
        stand(faction, spot);
        server.tell(faction, "table_returned", Tone.INFO, spot.x(), spot.z());
        server.mail.news(faction, "table_returned", spot.x(), spot.z());
    }
}
