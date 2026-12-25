package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient.Stance;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.net.ToServer.AllyAction;

import java.util.Locale;
import java.util.UUID;

public final class Alliances {
    private final FactionServer server;

    Alliances(FactionServer server) {
        this.server = server;
    }

    public static Stance stance(Faction own, Faction other) {
        boolean sent = own.offers.contains(other.id);
        boolean received = other.offers.contains(own.id);
        return sent ? received ? Stance.ALLIED : Stance.SENT : received ? Stance.RECEIVED : Stance.NEUTRAL;
    }

    private static boolean fits(AllyAction action, Stance stance) {
        return switch (action) {
            case OFFER -> stance == Stance.NEUTRAL;
            case ACCEPT, DECLINE -> stance == Stance.RECEIVED;
            case WITHDRAW -> stance == Stance.SENT;
            case END -> stance == Stance.ALLIED;
        };
    }

    public boolean change(Actor actor, UUID otherId, AllyAction action) {
        Faction own = server.membership.require(actor, Permission.DIPLOMACY);
        Faction other = server.realm.faction(otherId);
        if (own == null) {
            return false;
        }
        if (other == null || other == own || !fits(action, stance(own, other))) {
            return server.sync.deny(actor, "alliance_changed");
        }
        if (action == AllyAction.OFFER || action == AllyAction.ACCEPT) {
            if (server.wars.between(own.id, otherId) != null) {
                return server.sync.deny(actor, "alliance_at_war", other.name);
            }
            int limit = server.rules.allyLimit.get();
            if (server.realm.allies(own.id).size() >= limit
                || action == AllyAction.ACCEPT && server.realm.allies(otherId).size() >= limit) {
                return server.sync.deny(actor, "ally_limit", limit);
            }
        }
        switch (action) {
            case OFFER, ACCEPT -> own.offers.add(otherId);
            case DECLINE -> other.offers.remove(own.id);
            case WITHDRAW -> own.offers.remove(otherId);
            case END -> {
                own.offers.remove(otherId);
                other.offers.remove(own.id);
                server.wars.allianceEnded(own, other);
            }
        }
        letters(actor, own, other, action);
        server.realm.touch();
        server.sync.markSelf(own.id);
        server.sync.markSelf(otherId);
        if (server.rules.visibility.get() == me.danialisntcool.factionfriction.core.config.Rules.MapVisibility.ALLIES) {
            server.sync.resendLand();
        }
        server.sync.markSieges();
        String key = "alliance_" + action.name().toLowerCase(Locale.ROOT);
        Tone tone = action == AllyAction.END || action == AllyAction.DECLINE ? Tone.BAD : Tone.INFO;
        server.tell(own, key, tone, own.name, other.name);
        if (action != AllyAction.OFFER) {
            server.tell(other, key, tone, own.name, other.name);
        }
        return true;
    }

    private void letters(Actor actor, Faction own, Faction other, AllyAction action) {
        switch (action) {
            case OFFER -> server.mail.ask(other, Letter.Kind.ALLIANCE, own, actor.name(), own.id, "", own.name);
            case WITHDRAW -> server.mail.settle(other, Letter.Kind.ALLIANCE, own.id, Letter.Status.CLOSED);
            case ACCEPT -> {
                server.mail.settle(own, Letter.Kind.ALLIANCE, other.id, Letter.Status.ACCEPTED);
                server.mail.news(other, "alliance_accept", own.name, other.name);
            }
            case DECLINE -> {
                server.mail.settle(own, Letter.Kind.ALLIANCE, other.id, Letter.Status.DECLINED);
                server.mail.news(other, "alliance_decline", own.name, other.name);
            }
            case END -> server.mail.news(other, "alliance_end", own.name, other.name);
        }
    }
}