package me.danialisntcool.factionfriction.core.war;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Site;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Siege {
    public enum Hold { EMPTY, ATTACKERS, DEFENDERS, CONTESTED }

    public enum Outcome { ATTACKERS, DEFENDERS, CANCELLED }

    public final UUID id;
    public final UUID war;
    public final Site camp;
    public final ChunkRef target;
    public final UUID attacker;
    public final UUID defender;
    public long startsAt;
    public long endsAt;
    public final int goal;
    public final int breachRadius;
    public final int combatRadius;
    public final int campStrength;
    public int campHealth;
    public int attackScore;
    public int defenseScore;
    public int holdSeconds;
    public Hold hold = Hold.EMPTY;
    public boolean started;
    public final Map<String, Long> recentKills = new HashMap<>();
    public UUID awaited;
    public long returnBy;
    public long pausedAt;
    public final Map<UUID, Long> patience = new HashMap<>();
    public final Set<UUID> returned = new HashSet<>();
    public final Map<UUID, Long> lastSeen = new HashMap<>();

    public Siege(UUID id, UUID war, Site camp, ChunkRef target, UUID attacker, UUID defender, long startsAt, long endsAt,
                 int goal, int breachRadius, int combatRadius, int campStrength) {
        this.id = id;
        this.war = war;
        this.camp = camp;
        this.target = target;
        this.attacker = attacker;
        this.defender = defender;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.goal = goal;
        this.breachRadius = breachRadius;
        this.combatRadius = Math.max(breachRadius, combatRadius);
        this.campStrength = campStrength;
        this.campHealth = campStrength;
    }

    public boolean active(long time) {
        return awaited == null && time >= startsAt && time < endsAt;
    }

    public boolean paused() {
        return awaited != null;
    }

    public UUID enemyOf(UUID side) {
        return attacker.equals(side) ? defender : attacker;
    }

    public boolean involves(UUID faction) {
        return attacker.equals(faction) || defender.equals(faction);
    }

    public boolean inBreach(ChunkRef chunk) {
        return chunk.within(camp.chunk(), breachRadius) || chunk.equals(target);
    }

    public boolean inCombat(ChunkRef chunk) {
        return chunk.within(camp.chunk(), combatRadius) || chunk.equals(target);
    }

    public boolean overlaps(Site other, int radius) {
        return other.chunk().within(camp.chunk(), combatRadius + radius);
    }
}
