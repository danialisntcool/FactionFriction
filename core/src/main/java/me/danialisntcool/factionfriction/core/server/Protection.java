package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.war.Siege;

import java.util.Objects;
import java.util.UUID;

public final class Protection {
    private final FactionServer server;

    Protection(FactionServer server) {
        this.server = server;
    }

    public boolean allows(Actor actor, ChunkRef chunk, Permission need) {
        UUID owner = server.realm.claims.owner(chunk);
        if (actor == null) {
            return owner == null;
        }
        if (actor.bypass()) {
            return true;
        }
        UUID own = server.realm.factionId(actor.persona());
        if (!server.realm.sieges.isEmpty()) {
            Boolean verdict = siegeVerdict(own, owner, chunk);
            if (verdict != null) {
                return verdict;
            }
        }
        if (owner == null) {
            return !server.rules.guardWilderness.get() || need == Permission.INTERACT;
        }
        return holds(actor.persona(), own, owner, need);
    }

    private Boolean siegeVerdict(UUID own, UUID owner, ChunkRef chunk) {
        long now = server.port.ticks();
        for (Siege siege : server.realm.sieges.values()) {
            if (!siege.active(now)) {
                continue;
            }
            UUID side = server.conflict.side(siege, own);
            if (server.rules.breachAll.get() && siege.attacker.equals(side) && siege.defender.equals(owner)) {
                return true;
            }
            if (!siege.inCombat(chunk)) {
                continue;
            }
            boolean fighting = side != null;
            if (fighting && siege.inBreach(chunk) && (owner == null || siege.involves(owner))) {
                return true;
            }
            if (owner == null && server.rules.lockZone.get()) {
                return false;
            }
        }
        return null;
    }

    private boolean holds(UUID persona, UUID own, UUID owner, Permission need) {
        Faction faction = server.realm.faction(owner);
        if (faction == null) {
            return true;
        }
        if (owner.equals(own)) {
            return faction.permits(persona, need);
        }
        return server.realm.allied(own, owner) && switch (need) {
            case INTERACT -> server.rules.allyUse.get();
            case CONTAINERS -> server.rules.allyContainers.get();
            case BUILD, MACHINES -> server.rules.allyBuild.get();
            default -> false;
        };
    }

    public boolean controls(Actor actor, UUID owner, Permission need) {
        return owner == null || actor != null && (actor.bypass()
            || holds(actor.persona(), server.realm.factionId(actor.persona()), owner, need));
    }

    public boolean member(UUID persona, UUID owner, Permission need) {
        return holds(persona, server.realm.factionId(persona), owner, need);
    }

    public boolean foreign(UUID visitor, ChunkRef chunk) {
        UUID owner = server.realm.claims.owner(chunk);
        if (owner == null || owner.equals(visitor) || server.rules.allyBuild.get() && server.realm.allied(visitor, owner)) {
            return false;
        }
        Boolean verdict = visitor == null ? null : siegeVerdict(visitor, owner, chunk);
        return verdict == null || !verdict;
    }

    public boolean mayHurt(Actor attacker, Actor victim) {
        if (attacker.account().equals(victim.account()) || attacker.bypass()) {
            return true;
        }
        var realm = server.realm;
        UUID a = realm.factionId(attacker.persona());
        UUID b = realm.factionId(victim.persona());
        if (a != null && a.equals(b)) {
            return server.rules.friendlyFire.get();
        }
        if (realm.allied(a, b)) {
            return server.rules.allyFire.get();
        }
        if (!realm.sieges.isEmpty()) {
            if (server.conflict.shared(attacker, victim) != null) {
                return true;
            }
            if (server.rules.lockZone.get() && (inFight(attacker) || inFight(victim))) {
                return false;
            }
        }
        return server.rules.claimPvp.get()
            || realm.claims.owner(attacker.chunk()) == null && realm.claims.owner(victim.chunk()) == null;
    }

    private boolean inFight(Actor actor) {
        long now = server.port.ticks();
        UUID faction = server.realm.factionId(actor.persona());
        return server.realm.sieges.values().stream().anyMatch(siege -> siege.active(now) && siege.inCombat(actor.chunk())
            && server.conflict.side(siege, faction) != null);
    }

    public boolean friends(UUID first, UUID second) {
        return first != null && second != null && (first.equals(second) || server.realm.allied(first, second));
    }

    public boolean sameLand(ChunkRef from, ChunkRef to) {
        if (from.equals(to)) {
            return true;
        }
        UUID destination = server.realm.claims.owner(to);
        return destination == null || Objects.equals(server.realm.claims.owner(from), destination);
    }

    public boolean claimed(ChunkRef chunk) {
        return server.realm.claims.owner(chunk) != null;
    }
}
