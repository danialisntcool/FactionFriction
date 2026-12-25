package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.net.ToServer.AllyAction;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class Mail {
    private static final long TICKS = 20L;

    private final FactionServer server;
    private final Map<UUID, Long> lastSent = new HashMap<>();

    Mail(FactionServer server) {
        this.server = server;
    }

    private static List<String> words(Object... args) {
        return Arrays.stream(args).map(String::valueOf).toList();
    }

    private void deliver(Faction faction, Letter letter) {
        faction.inbox.addFirst(letter);
        while (faction.inbox.size() > server.rules.inboxLimit.get()) {
            server.sync.letterGone(faction, faction.inbox.removeLast().id);
        }
        server.realm.touch();
        server.sync.letter(faction, letter);
    }

    private void announce(Faction faction, Letter letter, Tone tone, Object... args) {
        deliver(faction, letter);
        server.tell(faction, "mail_" + letter.kind.name().toLowerCase(Locale.ROOT), tone, args);
    }

    void news(Faction faction, String key, Object... args) {
        deliver(faction, new Letter(UUID.randomUUID(), Letter.Kind.NEWS, null, "", null, "", "", server.port.now(), key, "",
            words(args), null, Letter.Status.NONE));
    }

    void war(Faction faction, Faction enemy, UUID war, String key, String reason) {
        deliver(faction, new Letter(UUID.randomUUID(), Letter.Kind.WAR, enemy.id, enemy.name, null, "", "", server.port.now(), key, reason,
            words(enemy.name), war, Letter.Status.NONE));
    }

    void ask(Faction faction, Letter.Kind kind, Faction from, String author, UUID about, String reason, Object... args) {
        if (faction.inbox.stream().anyMatch(letter -> open(letter, kind, about) && from.id.equals(letter.from))) {
            return;
        }
        announce(faction, new Letter(UUID.randomUUID(), kind, from.id, from.name, null, "", author, server.port.now(),
            kind.name().toLowerCase(Locale.ROOT), reason, words(args), about, Letter.Status.OPEN),
            kind == Letter.Kind.WAR_CALL ? Tone.WAR : Tone.INFO, args);
    }

    private static boolean open(Letter letter, Letter.Kind kind, UUID about) {
        return letter.kind == kind && letter.status == Letter.Status.OPEN && about.equals(letter.about);
    }

    boolean waiting(Faction faction, Letter.Kind kind, UUID about, UUID from) {
        return faction.inbox.stream().anyMatch(letter -> open(letter, kind, about) && from.equals(letter.from));
    }

    void settle(Faction faction, Letter.Kind kind, UUID about, Letter.Status status) {
        for (Letter letter : faction.inbox) {
            if (open(letter, kind, about)) {
                letter.status = status;
                server.realm.touch();
                server.sync.letter(faction, letter);
            }
        }
    }

    void settleEverywhere(UUID about) {
        for (Faction faction : server.realm.factions.values()) {
            for (Letter.Kind kind : Letter.Kind.values()) {
                if (kind.asks()) {
                    settle(faction, kind, about, Letter.Status.CLOSED);
                }
            }
        }
    }

    void expire() {
        long oldest = server.port.now() - server.rules.callMinutes.get() * 60_000L;
        for (Faction faction : server.realm.factions.values()) {
            for (Letter letter : faction.inbox) {
                if (letter.kind == Letter.Kind.WAR_CALL && letter.status == Letter.Status.OPEN && letter.sentAt < oldest) {
                    letter.status = Letter.Status.CLOSED;
                    server.realm.touch();
                    server.sync.letter(faction, letter);
                }
            }
        }
    }

    public boolean write(Actor actor, UUID target, String rawTitle, String rawText) {
        Faction own = server.membership.require(actor, Permission.MESSAGES);
        if (own == null) {
            return false;
        }
        String title = Letter.clean(rawTitle, Letter.TITLE_LIMIT, false);
        String text = Letter.clean(rawText, Letter.TEXT_LIMIT, true);
        if (title.isEmpty() || text.isEmpty()) {
            return server.sync.deny(actor, "letter_empty");
        }
        long wait = server.rules.letterPause.get() * TICKS;
        Long last = lastSent.get(actor.persona());
        if (last != null && server.port.ticks() - last < wait && server.port.ticks() >= last) {
            return server.sync.deny(actor, "letter_wait");
        }
        if (target == null) {
            var letter = new Letter(UUID.randomUUID(), Letter.Kind.ANNOUNCEMENT, own.id, own.name, null, "", actor.name(), server.port.now(),
                title, text, List.of(), null, Letter.Status.NONE);
            letter.readBy.add(actor.persona());
            announce(own, letter, Tone.INFO, title);
        } else {
            Faction other = server.realm.faction(target);
            if (other == null || other == own) {
                return server.sync.deny(actor, "faction_gone");
            }
            if (!server.rules.letters.get()) {
                return server.sync.deny(actor, "letters_disabled");
            }
            announce(other, new Letter(UUID.randomUUID(), Letter.Kind.MESSAGE, own.id, own.name, null, "", actor.name(), server.port.now(),
                title, text, List.of(), null, Letter.Status.NONE), Tone.INFO, own.name, title);
            var copy = new Letter(UUID.randomUUID(), Letter.Kind.MESSAGE, own.id, own.name, other.id, other.name, actor.name(),
                server.port.now(), title, text, List.of(), null, Letter.Status.NONE);
            copy.readBy.addAll(own.members.keySet());
            deliver(own, copy);
            server.sync.notice(actor.account(), "letter_sent", Tone.GOOD, other.name);
        }
        lastSent.put(actor.persona(), server.port.ticks());
        return true;
    }

    void broadcast(Actor admin, String title, String text) {
        for (Faction faction : server.realm.factions.values()) {
            announce(faction, new Letter(UUID.randomUUID(), Letter.Kind.SERVER, null, "", null, "", admin.name(), server.port.now(),
                title, text, List.of(), null, Letter.Status.NONE), Tone.INFO, title);
        }
    }

    private Letter find(Actor actor, Faction faction, UUID id) {
        Letter letter = faction == null ? null : faction.inbox.stream().filter(entry -> entry.id.equals(id)).findFirst().orElse(null);
        if (letter == null) {
            server.sync.deny(actor, "letter_gone");
        }
        return letter;
    }

    public void read(Actor actor, UUID id) {
        Faction faction = server.realm.factionOf(actor.persona());
        if (faction == null) {
            return;
        }
        for (Letter letter : faction.inbox) {
            if ((id == null || letter.id.equals(id)) && letter.readBy.add(actor.persona())) {
                server.realm.touch();
                server.sync.letter(actor, letter);
            }
        }
    }

    public boolean delete(Actor actor, UUID id) {
        Faction faction = server.membership.require(actor, Permission.MESSAGES);
        Letter letter = faction == null ? null : find(actor, faction, id);
        if (letter == null) {
            return false;
        }
        if (letter.status == Letter.Status.OPEN) {
            return server.sync.deny(actor, "letter_open");
        }
        faction.inbox.remove(letter);
        server.realm.touch();
        server.sync.letterGone(faction, id);
        return true;
    }

    public boolean answer(Actor actor, UUID id, boolean accept) {
        Faction faction = server.realm.factionOf(actor.persona());
        Letter letter = find(actor, faction, id);
        if (letter == null) {
            return false;
        }
        if (letter.status != Letter.Status.OPEN) {
            return server.sync.deny(actor, "letter_answered");
        }
        return switch (letter.kind) {
            case ALLIANCE -> server.alliances.change(actor, letter.from, accept ? AllyAction.ACCEPT : AllyAction.DECLINE);
            case WAR_CALL -> server.wars.answerCall(actor, letter, accept);
            case PEACE -> server.wars.answerPeace(actor, letter.about, accept);
            default -> false;
        };
    }
}
