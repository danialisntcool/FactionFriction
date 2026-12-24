package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient.Stance;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.net.ToServer.PactAction;

import java.util.Locale;
import java.util.UUID;

public final class Diplomacy {
    private final FactionServer server;

    Diplomacy(FactionServer server) {
        this.server = server;
    }

    public static Stance stance(Faction own, Faction other) {
        boolean sent = own.offers.contains(other.id);
        boolean received = other.offers.contains(own.id);
        return sent ? received ? Stance.ALLIED : Stance.SENT : received ? Stance.RECEIVED : Stance.NEUTRAL;
    }

    private static boolean fits(PactAction action, Stance stance) {
        return switch (action) {
            case OFFER -> stance == Stance.NEUTRAL;
            case ACCEPT, DECLINE -> stance == Stance.RECEIVED;
            case WITHDRAW -> stance == Stance.SENT;
            case END -> stance == Stance.ALLIED;
        };
    }

    public boolean change(Actor actor, UUID otherId, PactAction action) {
        Faction own = server.membership.require(actor, Permission.DIPLOMACY);
        Faction other = server.realm.faction(otherId);
        if (own == null) {
            return false;
        }
        if (other == null || other == own || !fits(action, stance(own, other))) {
            return server.sync.deny(actor, "pact_changed");
        }
        if (action == PactAction.OFFER || action == PactAction.ACCEPT) {
            if (server.realm.siegesOf(own.id).stream().anyMatch(siege -> siege.involves(otherId))) {
                return server.sync.deny(actor, "siege_busy");
            }
            int limit = server.rules.allyLimit.get();
            if (server.realm.allies(own.id).size() >= limit
                || action == PactAction.ACCEPT && server.realm.allies(otherId).size() >= limit) {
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
            }
        }
        server.realm.touch();
        server.sync.markSelf(own.id);
        server.sync.markSelf(otherId);
        if (server.rules.visibility.get() == me.danialisntcool.factionfriction.core.config.Rules.MapVisibility.ALLIES) {
            server.sync.resendLand();
        }
        server.sync.markSieges();
        String key = "pact_" + action.name().toLowerCase(Locale.ROOT);
        Tone tone = action == PactAction.END || action == PactAction.DECLINE ? Tone.BAD : Tone.INFO;
        server.tell(own, key, tone, own.name, other.name);
        server.tell(other, key, tone, own.name, other.name);
        return true;
    }
}
