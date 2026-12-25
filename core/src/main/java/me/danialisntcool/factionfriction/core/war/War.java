package me.danialisntcool.factionfriction.core.war;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public final class War {
    public static final int REASON_LIMIT = 160;

    public enum Stage { REVIEW, ACTIVE }

    public enum Outcome { ATTACKERS, DEFENDERS, PEACE, ENDED, DENIED }

    public final UUID id;
    public final UUID attacker;
    public final UUID defender;
    public final String reason;
    public final String author;
    public final long declaredAt;
    public Stage stage = Stage.REVIEW;
    public long startedAt;
    public UUID peaceOffer;
    public int attackWins;
    public int defenseWins;
    public final Set<UUID> attackAllies = new LinkedHashSet<>();
    public final Set<UUID> defendAllies = new LinkedHashSet<>();

    public War(UUID id, UUID attacker, UUID defender, String reason, String author, long declaredAt) {
        this.id = id;
        this.attacker = attacker;
        this.defender = defender;
        this.reason = reason;
        this.author = author;
        this.declaredAt = declaredAt;
    }

    public boolean leads(UUID faction) {
        return attacker.equals(faction) || defender.equals(faction);
    }

    public UUID enemyOf(UUID leader) {
        return attacker.equals(leader) ? defender : attacker;
    }

    public UUID side(UUID faction) {
        return attacker.equals(faction) || attackAllies.contains(faction) ? attacker
            : defender.equals(faction) || defendAllies.contains(faction) ? defender : null;
    }

    public Set<UUID> allies(UUID leader) {
        return attacker.equals(leader) ? attackAllies : defendAllies;
    }

    public Set<UUID> everyone() {
        var all = new LinkedHashSet<UUID>();
        all.add(attacker);
        all.add(defender);
        all.addAll(attackAllies);
        all.addAll(defendAllies);
        return all;
    }
}
