package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.config.Option;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.net.ToServer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class FactionServer {
    private static final int TICKS_PER_SECOND = 20;
    private static final int GREETING_TICKS = 40;
    private static final int UPKEEP_SECONDS = 60;

    public final ServerPort port;
    public final Rules rules;
    public final Realm realm;
    public final Sync sync;
    public final Membership membership;
    public final Alliances alliances;
    public final Mail mail;
    public final Wars wars;
    public final Admin admin;
    public final Territory territory;
    public final Conflict conflict;
    public final Protection protection;
    public final Personas personas;
    public final Comms comms;
    private final Map<UUID, Long> greeted = new HashMap<>();
    private Set<UUID> activeFactions = new HashSet<>();
    private int upkeep;

    public FactionServer(ServerPort port, Rules rules, Realm realm) {
        this.port = port;
        this.rules = rules;
        this.realm = realm;
        this.sync = new Sync(this);
        this.membership = new Membership(this);
        this.alliances = new Alliances(this);
        this.mail = new Mail(this);
        this.wars = new Wars(this);
        this.admin = new Admin(this);
        this.territory = new Territory(this);
        this.conflict = new Conflict(this);
        this.protection = new Protection(this);
        this.personas = new Personas(realm);
        this.comms = new Comms(this);
    }

    public void start() {
        long now = port.now();
        long downtime = realm.heartbeat == 0 ? 0 : Math.max(0, now - realm.heartbeat);
        for (Faction faction : realm.factions.values()) {
            territory.refreshForced(faction);
            faction.activeAt = faction.activeAt == 0 ? now : faction.activeAt + downtime;
            faction.tableBy += downtime;
        }
        conflict.restarted(downtime);
        realm.heartbeat = now;
    }

    public void stopping() {
        realm.heartbeat = port.now();
        realm.touch();
    }

    public void joined(UUID account) {
        Actor actor = port.actor(account);
        if (actor == null) {
            return;
        }
        Faction faction = realm.factionOf(actor.persona());
        if (faction != null) {
            var member = faction.members.get(actor.persona());
            member.name = actor.name();
            member.lastSeen = port.now();
            realm.touch();
            sync.markSelf(faction.id);
        }
        sync.welcome(actor);
        sync.identity(actor);
    }

    private void greet(Actor actor) {
        Faction faction = realm.factionOf(actor.persona());
        String lost = realm.retired.remove(actor.persona());
        if (faction != null) {
            conflict.greet(actor, faction);
        } else if (lost != null) {
            realm.touch();
            sync.notice(actor.account(), "faction_inactive", Tone.BAD, lost, rules.inactiveDays.get());
        }
    }

    public void left(Actor actor) {
        greeted.remove(actor.account());
        comms.left(actor.account());
        rested(actor.persona());
    }

    public void personaChanged(UUID account, UUID before) {
        rested(before);
        joined(account);
    }

    private void rested(UUID persona) {
        Faction faction = realm.factionOf(persona);
        if (faction != null) {
            faction.members.get(persona).lastSeen = port.now();
            realm.touch();
            sync.markSelf(faction.id);
        }
    }

    public void tick() {
        if (port.ticks() % TICKS_PER_SECOND == 0) {
            sync.operatorsChanged();
            second();
        }
        sync.flush();
    }

    private void second() {
        realm.heartbeat = port.now();
        membership.expireInvites();
        territory.second();
        wars.second();
        conflict.second();
        var active = new HashSet<UUID>();
        for (Actor actor : port.online()) {
            UUID faction = realm.factionId(actor.persona());
            if (faction != null && active.add(faction)) {
                realm.faction(faction).activeSeconds++;
                realm.faction(faction).activeAt = port.now();
                realm.touch();
            }
        }
        if (!active.equals(activeFactions)) {
            var changed = new HashSet<>(active);
            changed.addAll(activeFactions);
            activeFactions = active;
            changed.stream().map(realm::faction).filter(java.util.Objects::nonNull).forEach(territory::refreshForced);
        }
        if (++upkeep >= UPKEEP_SECONDS) {
            upkeep = 0;
            membership.retireInactive();
        }
    }

    public boolean active(UUID faction) {
        return activeFactions.contains(faction)
            || port.online().stream().anyMatch(actor -> faction.equals(realm.factionId(actor.persona())));
    }

    public void handle(UUID account, ToServer message) {
        Actor actor = port.actor(account);
        if (actor == null) {
            return;
        }
        if (message instanceof ToServer.Hello) {
            Long last = greeted.put(account, port.ticks());
            if (last == null || Math.abs(port.ticks() - last) >= GREETING_TICKS) {
                joined(account);
                greet(actor);
            }
        } else if (message instanceof ToServer.Create it) {
            membership.create(actor, it.table(), it.name(), it.tag(), it.color(), it.flag());
        } else if (message instanceof ToServer.Edit it) {
            membership.edit(actor, it.name(), it.tag(), it.motto(), it.color(), it.flag());
        } else if (message instanceof ToServer.Disband it) {
            membership.disband(actor, it.confirmation());
        } else if (message instanceof ToServer.Leave) {
            membership.leave(actor);
        } else if (message instanceof ToServer.Invite it) {
            membership.invite(actor, it.player());
        } else if (message instanceof ToServer.AnswerInvite it) {
            membership.answer(actor, it.faction(), it.accept());
        } else if (message instanceof ToServer.Kick it) {
            membership.kick(actor, it.member());
        } else if (message instanceof ToServer.AssignRank it) {
            membership.assign(actor, it.member(), it.rank());
        } else if (message instanceof ToServer.SaveRank it) {
            membership.saveRank(actor, it);
        } else if (message instanceof ToServer.DeleteRank it) {
            membership.deleteRank(actor, it.rank());
        } else if (message instanceof ToServer.Transfer it) {
            membership.transfer(actor, it.member());
        } else if (message instanceof ToServer.Land it) {
            territory.change(actor, it.action(), it.world(), it.chunks());
        } else if (message instanceof ToServer.Alliance it) {
            alliances.change(actor, it.faction(), it.action());
        } else if (message instanceof ToServer.DeclareWar it) {
            wars.declare(actor, it.faction(), it.reason());
        } else if (message instanceof ToServer.WarOrder it) {
            wars.order(actor, it.war(), it.action());
        } else if (message instanceof ToServer.StartSiege it) {
            conflict.startSiege(actor, it.camp(), it.target());
        } else if (message instanceof ToServer.SendLetter it) {
            mail.write(actor, it.faction(), it.title(), it.text());
        } else if (message instanceof ToServer.AnswerLetter it) {
            mail.answer(actor, it.letter(), it.accept());
        } else if (message instanceof ToServer.ReadLetter it) {
            mail.read(actor, it.letter());
        } else if (message instanceof ToServer.DeleteLetter it) {
            mail.delete(actor, it.letter());
        } else if (message instanceof ToServer.Admin it) {
            admin.run(actor, it);
        } else if (message instanceof ToServer.AdminLand it) {
            admin.land(actor, it.faction(), it.world(), it.chunks());
        } else if (message instanceof ToServer.SetRule it) {
            setRule(actor, it.path(), it.value());
        } else if (message instanceof ToServer.Rally) {
            comms.rally(actor);
        }
    }

    public boolean setRule(Actor actor, String path, String value) {
        Option<?> option = rules.find(path);
        if (!actor.operator()) {
            return sync.deny(actor, "operator_only");
        }
        if (option == null || !option.accept(value)) {
            return sync.deny(actor, "invalid_rule", path);
        }
        rulesChanged();
        return true;
    }

    public void rulesChanged() {
        port.rulesChanged();
        sync.rules();
        realm.factions.values().forEach(faction -> {
            territory.refreshForced(faction);
            sync.markSelf(faction.id);
        });
        sync.resendLand();
    }

    public void tell(Faction faction, String key, Tone tone, Object... args) {
        for (Actor actor : port.online()) {
            if (faction.id.equals(realm.factionId(actor.persona()))) {
                sync.notice(actor.account(), key, tone, args);
            }
        }
    }

    public void tellEveryone(String key, Tone tone, Object... args) {
        List.copyOf(port.online()).forEach(actor -> sync.notice(actor.account(), key, tone, args));
    }
}
