package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Comms {
    public static final int TEXT_LIMIT = 256;

    private final FactionServer server;
    private final Set<UUID> tuned = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> rallied = new HashMap<>();

    Comms(FactionServer server) {
        this.server = server;
    }

    public boolean tuned(UUID account) {
        return tuned.contains(account);
    }

    void left(UUID account) {
        tuned.remove(account);
        rallied.remove(account);
    }

    private Faction faction(Actor actor, boolean allowed) {
        Faction faction = server.realm.factionOf(actor.persona());
        if (faction != null && allowed) {
            return faction;
        }
        server.sync.deny(actor, faction == null ? "no_faction" : "turned_off");
        return null;
    }

    public boolean toggle(Actor actor) {
        if (tuned.remove(actor.account())) {
            server.sync.notice(actor.account(), "chat_everyone", Tone.INFO);
            return true;
        }
        if (faction(actor, server.rules.factionChat.get()) == null) {
            return false;
        }
        tuned.add(actor.account());
        server.sync.notice(actor.account(), "chat_faction", Tone.INFO);
        return true;
    }

    public boolean say(Actor actor, String raw) {
        Faction faction = faction(actor, server.rules.factionChat.get());
        if (faction == null) {
            tuned.remove(actor.account());
            return false;
        }
        String text = Letter.clean(raw, TEXT_LIMIT, false);
        if (text.isEmpty()) {
            return false;
        }
        Rank rank = faction.rankOf(actor.persona());
        members(faction).forEach(member -> server.sync.send(member.account(),
            new ToClient.Talk(faction.id, actor.name(), rank.name, rank.color, text)));
        server.port.audit("[" + faction.tag + "] " + actor.name() + ": " + text);
        return true;
    }

    public boolean rally(Actor actor) {
        Faction faction = faction(actor, server.rules.rally.get());
        if (faction == null) {
            return false;
        }
        long now = server.port.now();
        long wait = server.rules.rallyPause.get() * 1000L - (now - rallied.getOrDefault(actor.account(), 0L));
        if (wait > 0) {
            return server.sync.deny(actor, "rally_wait", (wait + 999) / 1000);
        }
        var others = members(faction).stream().filter(member -> !member.account().equals(actor.account())).toList();
        Site place = server.port.place(actor.account());
        if (others.isEmpty() || place == null || actor.spectator()) {
            return server.sync.deny(actor, "rally_nobody");
        }
        rallied.put(actor.account(), now);
        for (Actor member : others) {
            server.sync.send(member.account(), new ToClient.Rally(actor.account(), actor.name(), place, server.rules.rallySeconds.get()));
            server.sync.notice(member.account(), "rally", Tone.WAR, actor.name(), place.x(), place.z());
        }
        server.sync.notice(actor.account(), "rally_sent", Tone.GOOD, others.size());
        return true;
    }

    private List<Actor> members(Faction faction) {
        return server.port.online().stream().filter(actor -> faction.members.containsKey(actor.persona())).toList();
    }
}
