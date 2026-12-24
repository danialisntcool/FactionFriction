package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.claim.Claim;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.core.war.SiegeRecord;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Conflict {
    private static final long TICKS = 20L;
    private static final long MINUTE = 60_000L;
    private static final int RESYNC_SECONDS = 5;

    private final FactionServer server;
    private int resync;

    Conflict(FactionServer server) {
        this.server = server;
    }

    public UUID side(Siege siege, UUID faction) {
        if (faction == null) {
            return null;
        }
        if (siege.involves(faction)) {
            return faction;
        }
        if (!server.rules.allyJoin.get()) {
            return null;
        }
        boolean attackers = server.realm.allied(faction, siege.attacker);
        boolean defenders = server.realm.allied(faction, siege.defender);
        return attackers == defenders ? null : attackers ? siege.attacker : siege.defender;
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
        if (realm.allied(attacker.id, defender.id)) {
            return "allied";
        }
        if (defender.shieldUntil > now) {
            return "shielded";
        }
        if (attacker.shieldUntil > now && attacker.createdAt + rules.newShield.get() * MINUTE > now) {
            return "own_shield";
        }
        if (realm.cooldowns.getOrDefault(pair(attacker.id, defender.id), 0L) > now) {
            return "siege_cooldown";
        }
        if (rules.capital.get() == Rules.CapitalFate.LAST_STAND && isCapital(defender, target) && realm.claims.count(defender.id) > 1) {
            return "capital_protected";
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

    private boolean enoughOnline(Faction faction) {
        int percent = server.rules.onlinePercent.get();
        long online = server.port.online().stream()
            .filter(actor -> !actor.spectator() && faction.members.containsKey(actor.persona())).count();
        return percent == 0 || online > 0 && online * 100 >= faction.members.size() * (long) percent;
    }

    public boolean canPlace(Actor actor, Site camp) {
        var choices = targets(actor, camp, true);
        if (choices.isEmpty()) {
            return false;
        }
        if (choices.stream().noneMatch(target -> target.problem().isEmpty())) {
            return server.sync.deny(actor, choices.get(0).problem());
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

    public boolean declare(Actor actor, Site camp, ChunkRef target) {
        if (!actor.chunk().within(camp.chunk(), 1) || server.port.camp(camp) != ServerPort.CampState.STANDING
            || server.realm.siegeAt(camp) != null) {
            return server.sync.deny(actor, "camp_gone");
        }
        var choice = targets(actor, camp, true).stream().filter(option -> option.chunk().equals(target)).findFirst().orElse(null);
        if (choice == null) {
            return server.sync.deny(actor, "target_changed");
        }
        if (!choice.problem().isEmpty()) {
            return server.sync.deny(actor, choice.problem());
        }
        start(server.realm.factionOf(actor.persona()), camp, choice);
        return true;
    }

    private void start(Faction attacker, Site camp, ToClient.Target target) {
        var rules = server.rules;
        long starts = server.port.ticks() + rules.prepSeconds.get() * TICKS;
        var siege = new Siege(UUID.randomUUID(), camp, target.chunk(), attacker.id, target.defender(), starts,
            starts + rules.siegeSeconds.get() * TICKS, rules.goal.get(), rules.breachRadius.get(), rules.combatRadius.get(),
            rules.campHealth.get());
        server.realm.pendingCamps.remove(camp);
        server.realm.sieges.put(siege.id, siege);
        server.realm.touch();
        attacker.shieldUntil = 0;
        server.sync.markSieges();
        if (rules.prepSeconds.get() > 0) {
            announce(siege, "siege_declared", Tone.WAR, name(siege.attacker), name(siege.defender),
                siege.target.centerX(), siege.target.centerZ(), minutes(rules.prepSeconds.get()));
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

    static String minutes(long seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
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
                || realm.allied(siege.attacker, siege.defender) || !siege.defender.equals(realm.claims.owner(siege.target))
                || server.port.camp(siege.camp) == ServerPort.CampState.MISSING) {
                end(siege, Siege.Outcome.CANCELLED, "siege_cancelled");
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
        if (score >= siege.goal) {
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

    public boolean surrender(Actor actor, UUID siegeId) {
        Faction faction = server.membership.require(actor, Permission.SIEGE);
        Siege siege = server.realm.sieges.get(siegeId);
        if (faction == null) {
            return false;
        }
        if (siege == null || !siege.involves(faction.id) || !server.rules.surrender.get()) {
            return server.sync.deny(actor, "siege_gone");
        }
        boolean attackersGiveUp = siege.attacker.equals(faction.id);
        announce(siege, "surrendered", Tone.WAR, faction.name);
        end(siege, attackersGiveUp ? Siege.Outcome.DEFENDERS : Siege.Outcome.ATTACKERS,
            attackersGiveUp ? "defenders_won" : "attackers_won");
        return true;
    }

    public void cancelAll(Faction faction) {
        for (Siege siege : List.copyOf(server.realm.siegesOf(faction.id))) {
            end(siege, Siege.Outcome.CANCELLED, "siege_cancelled");
        }
    }

    private void end(Siege siege, Siege.Outcome outcome, String key) {
        var realm = server.realm;
        if (realm.sieges.remove(siege.id) == null) {
            return;
        }
        String attackerName = name(siege.attacker);
        String defenderName = name(siege.defender);
        realm.remember(new SiegeRecord(siege.id, outcome, siege.attacker, attackerName, siege.defender, defenderName,
            siege.attackScore, siege.defenseScore, siege.target.world(), siege.target.centerX(), siege.target.centerZ(), server.port.now()));
        server.port.clearCamp(siege.camp);
        announce(siege, key, outcome == Siege.Outcome.CANCELLED ? Tone.INFO : Tone.WAR, attackerName, defenderName,
            siege.attackScore, siege.defenseScore);
        server.sync.markSieges();
        server.sync.markLog();
        Faction attacker = realm.faction(siege.attacker);
        Faction defender = realm.faction(siege.defender);
        if (outcome == Siege.Outcome.CANCELLED || attacker == null || defender == null) {
            return;
        }
        long now = server.port.now();
        realm.cooldowns.put(pair(attacker.id, defender.id), now + server.rules.cooldown.get() * MINUTE);
        boolean captured = outcome == Siege.Outcome.ATTACKERS;
        (captured ? attacker : defender).wins++;
        (captured ? defender : attacker).losses++;
        if (captured) {
            defender.shieldUntil = now + server.rules.lossShield.get() * MINUTE;
            capture(siege, attacker, defender);
        }
        realm.touch();
        server.sync.card(attacker);
        server.sync.markSelf(attacker.id);
        if (realm.faction(defender.id) != null) {
            server.sync.card(defender);
            server.sync.markSelf(defender.id);
        }
    }

    private void capture(Siege siege, Faction attacker, Faction defender) {
        var claims = server.realm.claims;
        var fate = server.rules.capital.get();
        int radius = server.rules.captureRadius.get();
        var fallen = new ArrayList<ChunkRef>();
        fallen.add(siege.target);
        claims.land(defender.id).stream()
            .filter(chunk -> !chunk.equals(siege.target) && chunk.within(siege.target, radius))
            .filter(chunk -> fate != Rules.CapitalFate.LAST_STAND || !isCapital(defender, chunk)).forEach(fallen::add);
        boolean capitalFell = fallen.stream().anyMatch(chunk -> isCapital(defender, chunk));
        if (capitalFell && fate != Rules.CapitalFate.CAPTURE) {
            server.membership.dissolve(defender, "collapsed");
        } else if (capitalFell) {
            defender.table = null;
        }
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

    private void announce(Siege siege, String key, Tone tone, Object... args) {
        boolean detail = key.equals("siege_kill") || key.equals("siege_hold") || key.equals("camp_damaged");
        for (Actor actor : server.port.online()) {
            if (server.rules.broadcast.get() && !detail || side(siege, server.realm.factionId(actor.persona())) != null) {
                server.sync.notice(actor.account(), key, tone, args);
            }
        }
    }
}
