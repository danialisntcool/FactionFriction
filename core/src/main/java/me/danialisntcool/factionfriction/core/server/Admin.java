package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.claim.Claim;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.core.war.War;

import java.util.List;
import java.util.UUID;

public final class Admin {
    private static final int BONUS_LIMIT = 100_000;
    private static final int SHIELD_LIMIT = 525_600;

    private final FactionServer server;

    Admin(FactionServer server) {
        this.server = server;
    }

    public boolean run(Actor actor, ToServer.Admin order) {
        if (!actor.operator()) {
            return server.sync.deny(actor, "operator_only");
        }
        boolean done = switch (order.action()) {
            case APPROVE_WAR, DENY_WAR, END_WAR -> war(actor, order);
            case END_SIEGE -> siege(actor, order.subject());
            case BROADCAST -> broadcast(actor, order.title(), order.text());
            case BYPASS -> {
                server.sync.notice(actor.account(), server.port.toggleBypass(actor.account()) ? "bypass_on" : "bypass_off", Tone.INFO);
                server.sync.rules(actor.account());
                yield true;
            }
            default -> faction(actor, order);
        };
        if (done && order.action() != ToServer.AdminAction.INSPECT) {
            server.port.audit(actor.name() + " used " + order.action() + (order.subject() == null ? "" : " on " + order.subject()));
        }
        return done;
    }

    private boolean war(Actor actor, ToServer.Admin order) {
        War war = server.realm.wars.get(order.subject());
        boolean review = order.action() != ToServer.AdminAction.END_WAR;
        if (war == null || review != (war.stage == War.Stage.REVIEW)) {
            return server.sync.deny(actor, "war_gone");
        }
        Faction attacker = server.realm.faction(war.attacker);
        Faction defender = server.realm.faction(war.defender);
        switch (order.action()) {
            case APPROVE_WAR -> {
                server.tell(attacker, "war_approved", Tone.GOOD, defender.name);
                server.wars.begin(war);
            }
            case DENY_WAR -> server.wars.end(war, War.Outcome.DENIED, "war_denied", attacker.name, defender.name);
            default -> server.wars.end(war, War.Outcome.ENDED, "war_ended", attacker.name, defender.name);
        }
        return true;
    }

    private boolean siege(Actor actor, UUID id) {
        Siege siege = server.realm.sieges.get(id);
        if (siege == null) {
            return server.sync.deny(actor, "siege_gone");
        }
        server.conflict.end(siege, Siege.Outcome.CANCELLED, "siege_cancelled");
        return true;
    }

    private boolean broadcast(Actor actor, String rawTitle, String rawText) {
        String title = Letter.clean(rawTitle, Letter.TITLE_LIMIT, false);
        String text = Letter.clean(rawText, Letter.TEXT_LIMIT, true);
        if (title.isEmpty() || text.isEmpty()) {
            return server.sync.deny(actor, "letter_empty");
        }
        server.mail.broadcast(actor, title, text);
        server.sync.notice(actor.account(), "broadcast_sent", Tone.GOOD, server.realm.factions.size());
        return true;
    }

    private boolean faction(Actor actor, ToServer.Admin order) {
        Faction faction = server.realm.faction(order.subject());
        if (faction == null) {
            return server.sync.deny(actor, "faction_gone");
        }
        switch (order.action()) {
            case RENAME, RETAG -> {
                if (!server.membership.rename(actor, faction, order.action() == ToServer.AdminAction.RENAME, order.title())) {
                    return false;
                }
            }
            case SET_FOUNDER -> {
                if (!server.membership.crown(actor, faction, order.member())) {
                    return false;
                }
            }
            case KICK -> {
                if (!server.membership.expel(actor, faction, order.member())) {
                    return false;
                }
            }
            case BONUS_LAND -> faction.bonusLand = Math.max(-BONUS_LIMIT, Math.min(BONUS_LIMIT, order.value()));
            case SHIELD -> faction.shieldUntil = order.value() <= 0 ? 0
                : server.port.now() + Math.min(SHIELD_LIMIT, order.value()) * 60_000L;
            case CLEAR_LAND -> {
                for (ChunkRef chunk : List.copyOf(server.realm.claims.land(faction.id))) {
                    server.territory.release(faction, chunk);
                }
            }
            case DISBAND -> {
                server.membership.dissolve(faction, "disbanded");
                return true;
            }
            case VISIT -> {
                if (faction.table == null) {
                    return server.sync.deny(actor, "table_missing");
                }
                server.port.visit(actor.account(), faction.table);
                return true;
            }
            case INSPECT -> {
                server.sync.dossier(actor, faction);
                return true;
            }
            default -> {
                return false;
            }
        }
        server.realm.touch();
        server.sync.card(faction);
        server.sync.markSelf(faction.id);
        server.sync.dossier(actor, faction);
        server.sync.notice(actor.account(), "saved", Tone.GOOD);
        return true;
    }

    public boolean land(Actor actor, UUID owner, String world, List<Long> chunks) {
        if (!actor.operator()) {
            return server.sync.deny(actor, "operator_only");
        }
        Faction faction = server.realm.faction(owner);
        if (owner != null && faction == null || !server.port.worldExists(world)) {
            return server.sync.deny(actor, owner == null ? "blocked_world" : "faction_gone");
        }
        int changed = 0;
        for (long packed : chunks) {
            var chunk = new ChunkRef(world, ChunkRef.unpackX(packed), ChunkRef.unpackZ(packed));
            Faction previous = server.realm.faction(server.realm.claims.owner(chunk));
            if (previous == faction) {
                continue;
            }
            if (previous != null) {
                server.territory.release(previous, chunk);
            }
            if (faction != null) {
                server.territory.set(chunk, new Claim(faction.id, false));
                server.sync.card(faction);
                server.sync.markSelf(faction.id);
            }
            changed++;
        }
        server.sync.notice(actor.account(), faction == null ? "land_unclaim" : "admin_land", Tone.GOOD, changed, faction == null ? "" : faction.name);
        server.port.audit(actor.name() + " set the owner of " + changed + " chunks in " + world + " to " + (faction == null ? "nobody" : faction.name));
        return true;
    }
}
