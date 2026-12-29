package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.claim.Claim;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Clock;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.core.war.SiegeRecord;
import me.danialisntcool.factionfriction.core.war.War;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Conflict {
    private static final long TICKS = 20L;
    private static final long MINUTE = 60_000L;
    private static final int RESYNC_SECONDS = 5;
    private static final long RESTART_GRACE = 4 * MINUTE;
    private static final long LATE = 5_000L;

    private final FactionServer server;
    private int resync;

    Conflict(FactionServer server) {
        this.server = server;
    }

    public UUID side(Siege siege, UUID faction) {
        if (faction == null) {
            return null;
        }
        War war = server.realm.wars.get(siege.war);
        return siege.involves(faction) ? faction : war == null ? null : war.side(faction);
    }
    public List<ToClient.Target> targets(Actor actor, Site camp, boolean explain) {
        var realm = server.realm;
        Faction attacker = realm.factionOf(actor.persona());
        if (!server.rules.sieges.get()) {
            return none(actor, "sieges_disabled", explain);
        }
        if (attacker == null || !attacker.permits(actor.persona(), Permission.SIEGE) || actor.spectator()) {
            return none(actor, "no_permission", explain);
        }
        UUID campOwner = realm.claims.owner(camp.chunk());
        UUID pending = realm.pendingCamps.get(camp);
        if (pending != null && !pending.equals(attacker.id) || campOwner != null && !campOwner.equals(attacker.id)) {
            return none(actor, "camp_land", explain);
        }
        var targets = new ArrayList<ToClient.Target>();
        for (int[] step : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            ChunkRef chunk = camp.chunk().offset(step[0], step[1]);
            UUID owner = realm.claims.owner(chunk);
            if (owner != null && !owner.equals(attacker.id)) {
                targets.add(new ToClient.Target(chunk, owner, problem(attacker, realm.faction(owner), camp, chunk)));
            }
        }
        return targets.isEmpty() ? none(actor, "camp_adjacent", explain) : targets;
    }

    private List<ToClient.Target> none(Actor actor, String key, boolean explain) {
        if (explain) {
            server.sync.deny(actor, key);
        }
        return List.of();
    }

    private String problem(Faction attacker, Faction defender, Site camp, ChunkRef target) {
        var rules = server.rules;
        var realm = server.realm;
        long now = server.port.now();
        War war = server.wars.between(attacker.id, defender.id);
        if (war == null) {
            return "no_war";
        }
        if (war.stage != War.Stage.ACTIVE) {
            return "war_not_started";
        }
        if (server.wars.siegesAt(war) > now) {
            return "war_grace";
        }
        if (realm.cooldowns.getOrDefault(pair(attacker.id, defender.id), 0L) > now) {
            return "siege_cooldown";
        }
        if (rules.needBorder.get() && !realm.claims.touches(target, attacker.id)) {
            return "siege_needs_border";
        }
        int limit = rules.siegeLimit.get();
        if (realm.siegesOf(attacker.id).size() >= limit || realm.siegesOf(defender.id).size() >= limit
            || realm.siegesOf(attacker.id).stream().anyMatch(siege -> siege.involves(defender.id))) {
            return "siege_busy";
        }
        if (realm.claims.count(attacker.id) >= server.territory.claimLimit(attacker)) {
            return "claim_limit";
        }
        int radius = Math.max(rules.breachRadius.get(), rules.combatRadius.get());
        if (realm.sieges.values().stream().anyMatch(siege -> siege.overlaps(camp, radius))) {
            return "siege_overlap";
        }
        return enoughOnline(attacker) && enoughOnline(defender) ? "" : "siege_online";
    }

    private static String pair(UUID attacker, UUID defender) {
        return attacker + ">" + defender;
    }

    private static boolean isCapital(Faction faction, ChunkRef chunk) {
        return faction.table != null && faction.table.chunk().equals(chunk);
    }

    public boolean capital(Siege siege) {
        Faction defender = server.realm.faction(siege.defender);
        return defender != null && isCapital(defender, siege.target);
    }

    private long online(Faction faction) {
        return server.port.online().stream()
            .filter(actor -> !actor.spectator() && faction.members.containsKey(actor.persona())).count();
    }

    private boolean assembled(Faction faction) {
        long online = online(faction);
        return online > 0 && online * 100 >= faction.members.size() * (long) server.rules.onlinePercent.get();
    }

    private boolean enoughOnline(Faction faction) {
        return server.rules.onlinePercent.get() == 0 || assembled(faction);
    }

    void restarted(long downtime) {
        long until = server.port.now() + RESTART_GRACE;
        for (Siege siege : server.realm.sieges.values()) {
            siege.lastSeen.put(siege.attacker, until);
            siege.lastSeen.put(siege.defender, until);
            if (siege.paused()) {
                siege.returnBy += downtime;
            }
        }
    }

    private boolean paused(Siege siege) {
        long now = server.port.now();
        long allowance = server.rules.returnMinutes.get() * MINUTE;
        if (!siege.paused()) {
            UUID gone = null;
            for (UUID side : List.of(siege.attacker, siege.defender)) {
                if (online(server.realm.faction(side)) > 0) {
                    siege.lastSeen.put(side, now);
                }
                long seen = siege.lastSeen.computeIfAbsent(side, key -> now);
                if (allowance > 0 && !siege.returned.contains(side) && now - seen >= server.rules.logoutSeconds.get() * 1000L
                    && (gone == null || seen < siege.lastSeen.get(gone))) {
                    gone = side;
                }
            }
            if (gone == null) {
                return false;
            }
            siege.pausedAt = server.port.ticks();
            await(siege, gone, siege.lastSeen.get(gone) + server.rules.logoutSeconds.get() * 1000L);
            return true;
        }
        Faction awaited = server.realm.faction(siege.awaited);
        boolean late = now - siege.returnBy > LATE;
        if (allowance == 0 || !late && (assembled(awaited) || now >= siege.returnBy && online(awaited) > 0)) {
            UUID other = siege.enemyOf(siege.awaited);
            siege.patience.put(siege.awaited, Math.max(0, siege.returnBy - now));
            if (allowance > 0 && online(server.realm.faction(other)) == 0 && !siege.returned.contains(other)) {
                await(siege, other, now);
            } else {
                resume(siege, awaited);
            }
        } else if (now >= siege.returnBy) {
            forfeit(siege);
        }
        return true;
    }

    private void await(Siege siege, UUID side, long since) {
        long left = siege.patience.computeIfAbsent(side, key -> server.rules.returnMinutes.get() * MINUTE);
        siege.awaited = side;
        siege.returnBy = since + left;
        siege.hold = Siege.Hold.EMPTY;
        siege.holdSeconds = 0;
        server.realm.touch();
        server.sync.markSieges();
        Object[] args = {name(side), Clock.text((siege.returnBy - server.port.now() + 999) / 1000)};
        announce(siege, "siege_paused", Tone.WAR, args);
        news(siege, "siege_paused", args);
    }

    private void resume(Siege siege, Faction back) {
        long rested = server.port.ticks() - siege.pausedAt;
        siege.startsAt += rested;
        siege.endsAt += rested;
        siege.awaited = null;
        siege.returned.addAll(siege.patience.keySet());
        siege.lastSeen.clear();
        server.realm.touch();
        server.sync.markSieges();
        announce(siege, "siege_resumed", Tone.WAR, back.name);
    }

    private void forfeit(Siege siege) {
        boolean attackers = siege.awaited.equals(siege.defender);
        War war = server.realm.wars.get(siege.war);
        if (attackers && capital(siege)) {
            server.wars.forfeit(war, server.realm.faction(siege.attacker), server.realm.faction(siege.defender));
            return;
        }
        end(siege, attackers ? Siege.Outcome.ATTACKERS : Siege.Outcome.DEFENDERS, attackers ? "defenders_absent" : "attackers_absent");
    }

    void greet(Actor actor, Faction faction) {
        for (Siege siege : server.realm.siegesOf(faction.id)) {
            if (faction.id.equals(siege.awaited)) {
                server.sync.notice(actor.account(), "siege_needs_you", Tone.WAR, Clock.text((siege.returnBy - server.port.now()) / 1000));
            }
        }
    }

    public boolean canPlace(Actor actor, Site camp) {
        var choices = targets(actor, camp, true);
        if (choices.isEmpty()) {
            return false;
        }
        if (choices.stream().noneMatch(target -> target.problem().isEmpty())) {
            return server.sync.deny(actor, choices.get(0).problem(), server.realm.faction(choices.get(0).defender()).name);
        }
        return true;
    }

    public void campPlaced(Actor actor, Site camp) {
        var choices = targets(actor, camp, true);
        if (choices.size() == 1 && choices.get(0).problem().isEmpty()) {
            start(server.realm.factionOf(actor.persona()), camp, choices.get(0));
        } else if (!choices.isEmpty()) {
            server.realm.pendingCamps.put(camp, server.realm.factionId(actor.persona()));
            server.realm.touch();
            openCamp(actor, camp);
        }
    }

    public void campRemoved(Site camp) {
        if (server.realm.pendingCamps.remove(camp) != null) {
            server.realm.touch();
        }
    }

    public void openCamp(Actor actor, Site camp) {
        Siege siege = server.realm.siegeAt(camp);
        if (siege != null) {
            server.sync.sieges(actor);
            server.port.send(actor.account(), ToClient.encode(new ToClient.Camp(camp, List.of())));
            return;
        }
        var choices = targets(actor, camp, true);
        if (!choices.isEmpty()) {
            server.port.send(actor.account(), ToClient.encode(new ToClient.Camp(camp, choices)));
        }
    }

    public boolean startSiege(Actor actor, Site camp, ChunkRef target) {
        if (!actor.chunk().within(camp.chunk(), 1) || server.port.camp(camp) != ServerPort.CampState.STANDING
            || server.realm.siegeAt(camp) != null) {
            return server.sync.deny(actor, "camp_gone");
        }
        var choice = targets(actor, camp, true).stream().filter(option -> option.chunk().equals(target)).findFirst().orElse(null);
        if (choice == null) {
            return server.sync.deny(actor, "target_changed");
        }
        if (!choice.problem().isEmpty()) {
            return server.sync.deny(actor, choice.problem(), server.realm.faction(choice.defender()).name);
        }
        start(server.realm.factionOf(actor.persona()), camp, choice);
        return true;
    }

    private void start(Faction attacker, Site camp, ToClient.Target target) {
        var rules = server.rules;
        long starts = server.port.ticks() + rules.prepSeconds.get() * TICKS;
        War war = server.wars.between(attacker.id, target.defender());
        var siege = new Siege(UUID.randomUUID(), war.id, camp, target.chunk(), attacker.id, target.defender(), starts,
            starts + rules.siegeSeconds.get() * TICKS, rules.goal.get(), rules.breachRadius.get(), rules.combatRadius.get(),
            rules.campHealth.get());
        server.realm.pendingCamps.remove(camp);
        server.realm.sieges.put(siege.id, siege);
        server.realm.touch();
        attacker.shieldUntil = 0;
        server.sync.markSieges();
        if (rules.prepSeconds.get() > 0) {
            announce(siege, "siege_declared", Tone.WAR, name(siege.attacker), name(siege.defender),
                siege.target.centerX(), siege.target.centerZ(), Clock.text(rules.prepSeconds.get()));
        } else {
            begin(siege);
        }
    }

    private void begin(Siege siege) {
        siege.started = true;
        server.realm.touch();
        server.sync.markSieges();
        announce(siege, "siege_started", Tone.WAR, name(siege.attacker), name(siege.defender),
            siege.target.centerX(), siege.target.centerZ());
    }

    void second() {
        var realm = server.realm;
        realm.cooldowns.values().removeIf(until -> until <= server.port.now());
        if (realm.sieges.isEmpty()) {
            return;
        }
        long now = server.port.ticks();
        for (Siege siege : List.copyOf(realm.sieges.values())) {
            if (!realm.sieges.containsKey(siege.id)) {
                continue;
            }
            if (realm.faction(siege.attacker) == null || realm.faction(siege.defender) == null
                || !realm.wars.containsKey(siege.war) || !siege.defender.equals(realm.claims.owner(siege.target))
                || server.port.camp(siege.camp) == ServerPort.CampState.MISSING) {
                end(siege, Siege.Outcome.CANCELLED, "siege_cancelled");
            } else if (paused(siege)) {
                continue;
            } else if (now >= siege.endsAt) {
                expire(siege);
            } else if (now >= siege.startsAt) {
                if (!siege.started) {
                    begin(siege);
                }
                hold(siege);
            }
        }
        if (++resync >= RESYNC_SECONDS) {
            resync = 0;
            server.sync.markSieges();
        }
    }

    private void expire(Siege siege) {
        if (capital(siege)) {
            end(siege, Siege.Outcome.DEFENDERS, "defenders_won");
            return;
        }
        if (siege.attackScore != siege.defenseScore) {
            boolean attackers = siege.attackScore > siege.defenseScore;
            end(siege, attackers ? Siege.Outcome.ATTACKERS : Siege.Outcome.DEFENDERS, attackers ? "attackers_won" : "defenders_won");
            return;
        }
        switch (server.rules.tie.get()) {
            case ATTACKERS -> end(siege, Siege.Outcome.ATTACKERS, "attackers_won");
            case DEFENDERS -> end(siege, Siege.Outcome.DEFENDERS, "defenders_won");
            case DRAW -> end(siege, Siege.Outcome.CANCELLED, "siege_draw");
        }
    }

    private void hold(Siege siege) {
        int needed = server.rules.holdSeconds.get();
        if (needed == 0) {
            return;
        }
        boolean attackers = false;
        boolean defenders = false;
        for (Actor actor : server.port.online()) {
            if (actor.spectator() || !actor.chunk().equals(siege.target)) {
                continue;
            }
            UUID side = side(siege, server.realm.factionId(actor.persona()));
            attackers |= siege.attacker.equals(side);
            defenders |= siege.defender.equals(side);
        }
        var state = attackers ? defenders ? Siege.Hold.CONTESTED : Siege.Hold.ATTACKERS
            : defenders ? Siege.Hold.DEFENDERS : Siege.Hold.EMPTY;
        if (state != siege.hold) {
            siege.hold = state;
            server.sync.markSieges();
        }
        if (state == Siege.Hold.CONTESTED) {
            return;
        }
        if (state != Siege.Hold.ATTACKERS) {
            siege.holdSeconds = 0;
        } else if (++siege.holdSeconds >= needed) {
            siege.holdSeconds = 0;
            announce(siege, "siege_hold", Tone.WAR, name(siege.attacker));
            award(siege, true, server.rules.holdPoints.get());
        }
        server.realm.touch();
    }

    private void award(Siege siege, boolean attackers, int points) {
        if (points == 0) {
            return;
        }
        int score = attackers ? siege.attackScore += points : (siege.defenseScore += points);
        server.realm.touch();
        server.sync.markSieges();
        if (score >= siege.goal && !(attackers && capital(siege))) {
            end(siege, attackers ? Siege.Outcome.ATTACKERS : Siege.Outcome.DEFENDERS, attackers ? "attackers_won" : "defenders_won");
        }
    }

    public Siege shared(Actor first, Actor second) {
        long now = server.port.ticks();
        UUID a = server.realm.factionId(first.persona());
        UUID b = server.realm.factionId(second.persona());
        for (Siege siege : server.realm.sieges.values()) {
            UUID left = side(siege, a);
            UUID right = side(siege, b);
            if (siege.active(now) && left != null && right != null && !left.equals(right)
                && siege.inCombat(first.chunk()) && siege.inCombat(second.chunk())) {
                return siege;
            }
        }
        return null;
    }

    public void killed(Actor killer, Actor victim) {
        if (killer.account().equals(victim.account()) || killer.spectator()) {
            return;
        }
        Siege siege = shared(killer, victim);
        if (siege == null) {
            return;
        }
        long now = server.port.ticks();
        String key = killer.persona() + ">" + victim.persona();
        Long last = siege.recentKills.put(key, now);
        if (last != null && now - last < server.rules.repeatKill.get() * TICKS) {
            return;
        }
        boolean attackers = siege.attacker.equals(side(siege, server.realm.factionId(killer.persona())));
        announce(siege, "siege_kill", Tone.WAR, killer.name(), victim.name());
        award(siege, attackers, server.rules.killPoints.get());
    }

    public boolean campBroken(Actor actor, Site camp) {
        Siege siege = server.realm.siegeAt(camp);
        if (siege == null) {
            UUID pending = server.realm.pendingCamps.get(camp);
            return pending == null || pending.equals(server.realm.factionId(actor.persona())) || actor.bypass()
                || server.sync.deny(actor, "protected");
        }
        if (actor.bypass()) {
            end(siege, Siege.Outcome.CANCELLED, "siege_cancelled");
            return false;
        }
        boolean defending = siege.defender.equals(side(siege, server.realm.factionId(actor.persona())));
        if (!defending || !siege.active(server.port.ticks()) || siege.campStrength == 0) {
            return server.sync.deny(actor, "camp_protected");
        }
        siege.campHealth--;
        server.realm.touch();
        server.sync.markSieges();
        if (siege.campHealth <= 0) {
            end(siege, Siege.Outcome.DEFENDERS, "camp_destroyed");
        } else {
            announce(siege, "camp_damaged", Tone.WAR, siege.campHealth, siege.campStrength);
        }
        return false;
    }

    void close(Siege siege, Siege.Outcome outcome) {
        var realm = server.realm;
        if (realm.sieges.remove(siege.id) == null) {
            return;
        }
        realm.remember(new SiegeRecord(siege.id, outcome, siege.attacker, name(siege.attacker), siege.defender, name(siege.defender),
            siege.attackScore, siege.defenseScore, siege.target.world(), siege.target.centerX(), siege.target.centerZ(), server.port.now()));
        server.port.clearCamp(siege.camp);
        for (UUID side : new UUID[] {siege.attacker, siege.defender}) {
            Faction faction = realm.faction(side);
            if (faction != null) {
                faction.tableDamage = 0;
            }
        }
        server.sync.markSieges();
        server.sync.markLog();
    }

    void end(Siege siege, Siege.Outcome outcome, String key) {
        var realm = server.realm;
        if (!realm.sieges.containsKey(siege.id)) {
            return;
        }
        Object[] args = {name(siege.attacker), name(siege.defender), siege.attackScore, siege.defenseScore};
        announce(siege, key, outcome == Siege.Outcome.CANCELLED ? Tone.INFO : Tone.WAR, args);
        close(siege, outcome);
        Faction attacker = realm.faction(siege.attacker);
        Faction defender = realm.faction(siege.defender);
        War war = realm.wars.get(siege.war);
        news(siege, key, args);
        if (outcome == Siege.Outcome.CANCELLED || attacker == null || defender == null || war == null) {
            return;
        }
        realm.cooldowns.put(pair(attacker.id, defender.id), server.port.now() + server.rules.pause.get() * MINUTE);
        boolean captured = outcome == Siege.Outcome.ATTACKERS;
        if (war.attacker.equals(captured ? attacker.id : defender.id)) {
            war.attackWins++;
        } else {
            war.defenseWins++;
        }
        if (captured) {
            capture(siege, attacker, defender);
        }
        realm.touch();
        server.sync.markWars();
        server.sync.card(attacker);
        server.sync.markSelf(attacker.id);
        server.sync.card(defender);
        server.sync.markSelf(defender.id);
    }

    private void capture(Siege siege, Faction attacker, Faction defender) {
        var claims = server.realm.claims;
        int radius = server.rules.captureRadius.get();
        var fallen = new ArrayList<ChunkRef>();
        fallen.add(siege.target);
        claims.land(defender.id).stream().filter(chunk -> !chunk.equals(siege.target) && chunk.within(siege.target, radius))
            .filter(chunk -> !isCapital(defender, chunk)).forEach(fallen::add);
        for (ChunkRef chunk : fallen) {
            if (chunk.equals(siege.target) || claims.count(attacker.id) < server.territory.claimLimit(attacker)) {
                server.territory.set(chunk, new Claim(attacker.id, false));
            }
        }
    }
    private String name(UUID faction) {
        Faction found = server.realm.faction(faction);
        return found == null ? "?" : found.name;
    }

    private void news(Siege siege, String key, Object... args) {
        for (UUID side : List.of(siege.attacker, siege.defender)) {
            Faction faction = server.realm.faction(side);
            if (faction != null) {
                server.mail.news(faction, key, args);
            }
        }
    }

    private void announce(Siege siege, String key, Tone tone, Object... args) {
        boolean detail = key.equals("siege_kill") || key.equals("siege_hold") || key.equals("camp_damaged");
        for (Actor actor : server.port.online()) {
            if (server.rules.broadcast.get() && !detail || side(siege, server.realm.factionId(actor.persona())) != null) {
                server.sync.notice(actor.account(), key, tone, args);
            }
        }
    }
}
