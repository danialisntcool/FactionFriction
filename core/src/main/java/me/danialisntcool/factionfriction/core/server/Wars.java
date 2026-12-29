package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.claim.Claim;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient.Tone;
import me.danialisntcool.factionfriction.core.net.ToServer.WarAction;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.core.war.War;
import me.danialisntcool.factionfriction.core.war.WarRecord;

import java.util.List;
import java.util.UUID;

public final class Wars {
    private static final long MINUTE = 60_000L;
    private static final long DAY = 86_400_000L;
    private static final long CALL_PAUSE = 5 * MINUTE;

    private final FactionServer server;

    Wars(FactionServer server) {
        this.server = server;
    }

    private Realm realm() {
        return server.realm;
    }

    public War between(UUID first, UUID second) {
        return realm().wars.values().stream().filter(war -> war.leads(first) && war.leads(second)).findFirst().orElse(null);
    }

    public List<War> led(UUID faction) {
        return realm().wars.values().stream().filter(war -> war.leads(faction)).toList();
    }

    public boolean atWar(UUID faction) {
        return realm().wars.values().stream().anyMatch(war -> war.stage == War.Stage.ACTIVE && war.leads(faction));
    }

    public long siegesAt(War war) {
        return war.startedAt + server.rules.graceMinutes.get() * MINUTE;
    }

    private static String cooldown(UUID first, UUID second) {
        return "war>" + (first.compareTo(second) < 0 ? first + ">" + second : second + ">" + first);
    }

    private String problem(Faction own, Faction target) {
        long now = server.port.now();
        if (!server.rules.wars.get()) {
            return "wars_disabled";
        }
        if (realm().allied(own.id, target.id)) {
            return "allied";
        }
        if (between(own.id, target.id) != null) {
            return "war_exists";
        }
        if (led(own.id).size() >= server.rules.warLimit.get()) {
            return "war_limit";
        }
        if (target.shieldUntil > now) {
            return "shielded";
        }
        if (own.shieldUntil > now && own.createdAt + server.rules.newShield.get() * MINUTE > now) {
            return "own_shield";
        }
        return realm().cooldowns.getOrDefault(cooldown(own.id, target.id), 0L) > now ? "war_cooldown" : null;
    }

    public boolean declare(Actor actor, UUID targetId, String rawReason) {
        Faction own = server.membership.require(actor, Permission.SIEGE);
        if (own == null) {
            return false;
        }
        Faction target = realm().faction(targetId);
        if (target == null || target == own) {
            return server.sync.deny(actor, "faction_gone");
        }
        String reason = Letter.clean(rawReason, War.REASON_LIMIT, false);
        if (reason.length() < Math.max(1, server.rules.reasonMin.get())) {
            return server.sync.deny(actor, "war_reason", Math.max(1, server.rules.reasonMin.get()));
        }
        String problem = problem(own, target);
        if (problem != null) {
            return server.sync.deny(actor, problem, problem.equals("war_limit") ? server.rules.warLimit.get() : target.name);
        }
        var war = new War(UUID.randomUUID(), own.id, target.id, reason, actor.name(), server.port.now());
        realm().wars.put(war.id, war);
        realm().touch();
        if (server.rules.approval.get()) {
            server.sync.markWars();
            server.tell(own, "war_waiting", Tone.INFO, target.name);
            for (Actor other : server.port.online()) {
                if (other.operator()) {
                    server.sync.notice(other.account(), "war_review", Tone.WAR, own.name, target.name);
                }
            }
        } else {
            begin(war);
        }
        return true;
    }

    void begin(War war) {
        Faction attacker = realm().faction(war.attacker);
        Faction defender = realm().faction(war.defender);
        war.stage = War.Stage.ACTIVE;
        war.startedAt = server.port.now();
        attacker.shieldUntil = 0;
        attacker.tableBy = 0;
        defender.tableBy = 0;
        realm().touch();
        server.sync.markWars();
        server.sync.markSelf(attacker.id);
        server.mail.war(attacker, defender, war.id, "war_sent", war.reason);
        server.mail.war(defender, attacker, war.id, "war_received", war.reason);
        if (server.rules.broadcast.get()) {
            server.tellEveryone("war_declared", Tone.WAR, attacker.name, defender.name, war.reason);
        } else {
            server.tell(attacker, "war_declared", Tone.WAR, attacker.name, defender.name, war.reason);
            server.tell(defender, "war_declared", Tone.WAR, attacker.name, defender.name, war.reason);
        }
        call(war, attacker, attacker.name);
        call(war, defender, defender.name);
    }

    private int call(War war, Faction leader, String author) {
        if (!server.rules.allyJoin.get()) {
            return 0;
        }
        Faction enemy = realm().faction(war.enemyOf(leader.id));
        int asked = 0;
        for (Faction ally : realm().allies(leader.id)) {
            if (war.side(ally.id) == null) {
                server.mail.ask(ally, Letter.Kind.WAR_CALL, leader, author, war.id, war.reason, leader.name, enemy.name);
                asked++;
            }
        }
        return asked;
    }

    boolean answerCall(Actor actor, Letter letter, boolean accept) {
        Faction own = server.membership.require(actor, Permission.SIEGE);
        if (own == null) {
            return false;
        }
        War war = realm().wars.get(letter.about);
        if (war == null || war.stage != War.Stage.ACTIVE || !war.leads(letter.from) || war.side(own.id) != null
            || !realm().allied(own.id, letter.from)) {
            server.mail.settle(own, Letter.Kind.WAR_CALL, letter.about, Letter.Status.CLOSED);
            return server.sync.deny(actor, "war_gone");
        }
        Faction leader = realm().faction(letter.from);
        if (!accept) {
            letter.status = Letter.Status.DECLINED;
            realm().touch();
            server.sync.letter(own, letter);
            server.tell(leader, "call_declined", Tone.BAD, own.name);
            server.mail.news(leader, "call_declined", own.name);
            server.sync.markWars();
            return true;
        }
        war.allies(leader.id).add(own.id);
        letter.status = Letter.Status.ACCEPTED;
        server.sync.letter(own, letter);
        server.mail.settle(own, Letter.Kind.WAR_CALL, war.id, Letter.Status.CLOSED);
        realm().touch();
        server.sync.markWars();
        server.sync.markSieges();
        tell(war, "call_accepted", Tone.WAR, own.name, leader.name);
        news(war, "call_accepted", own.name, leader.name);
        return true;
    }

    public boolean order(Actor actor, UUID warId, WarAction action) {
        Faction own = server.membership.require(actor, Permission.SIEGE);
        if (own == null) {
            return false;
        }
        War war = realm().wars.get(warId);
        if (war == null || war.side(own.id) == null) {
            return server.sync.deny(actor, "war_gone");
        }
        if (action == WarAction.STOP_HELPING) {
            if (war.leads(own.id)) {
                return server.sync.deny(actor, "war_gone");
            }
            leaveSide(war, own);
            return true;
        }
        if (!war.leads(own.id)) {
            return server.sync.deny(actor, "war_leaders_only");
        }
        if (action == WarAction.WITHDRAW) {
            if (war.stage != War.Stage.REVIEW) {
                return server.sync.deny(actor, "war_gone");
            }
            remove(war);
            server.tell(own, "war_withdrawn", Tone.INFO, name(war.defender));
            return true;
        }
        if (war.stage != War.Stage.ACTIVE) {
            return server.sync.deny(actor, "war_not_started");
        }
        Faction enemy = realm().faction(war.enemyOf(own.id));
        switch (action) {
            case CALL_ALLIES -> {
                String key = "call>" + war.id + ">" + own.id;
                if (realm().cooldowns.getOrDefault(key, 0L) > server.port.now()) {
                    return server.sync.deny(actor, "call_wait");
                }
                int asked = call(war, own, actor.name());
                if (asked == 0) {
                    return server.sync.deny(actor, "call_nobody");
                }
                realm().cooldowns.put(key, server.port.now() + CALL_PAUSE);
                realm().touch();
                server.sync.markWars();
                server.sync.notice(actor.account(), "call_sent", Tone.GOOD, asked);
            }
            case OFFER_PEACE -> {
                if (enemy.id.equals(war.peaceOffer)) {
                    return answerPeace(actor, war.id, true);
                }
                war.peaceOffer = own.id;
                realm().touch();
                server.sync.markWars();
                server.mail.ask(enemy, Letter.Kind.PEACE, own, actor.name(), war.id, "", own.name);
                server.sync.notice(actor.account(), "peace_sent", Tone.GOOD, enemy.name);
            }
            case WITHDRAW_PEACE -> {
                if (own.id.equals(war.peaceOffer)) {
                    war.peaceOffer = null;
                    realm().touch();
                    server.mail.settle(enemy, Letter.Kind.PEACE, war.id, Letter.Status.CLOSED);
                    server.sync.markWars();
                }
            }
            case SURRENDER -> {
                if (!server.rules.surrender.get()) {
                    return server.sync.deny(actor, "surrender_disabled");
                }
                win(war, enemy, own, "war_surrendered", false);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    boolean answerPeace(Actor actor, UUID warId, boolean accept) {
        Faction own = server.membership.require(actor, Permission.SIEGE);
        if (own == null) {
            return false;
        }
        War war = realm().wars.get(warId);
        if (war == null || !war.leads(own.id) || !war.enemyOf(own.id).equals(war.peaceOffer)) {
            return server.sync.deny(actor, "war_gone");
        }
        if (accept) {
            server.mail.settle(own, Letter.Kind.PEACE, war.id, Letter.Status.ACCEPTED);
            end(war, War.Outcome.PEACE, "war_peace", name(war.attacker), name(war.defender));
            return true;
        }
        Faction enemy = realm().faction(war.peaceOffer);
        war.peaceOffer = null;
        realm().touch();
        server.mail.settle(own, Letter.Kind.PEACE, war.id, Letter.Status.DECLINED);
        server.sync.markWars();
        server.tell(enemy, "peace_declined", Tone.BAD, own.name);
        server.mail.news(enemy, "peace_declined", own.name);
        return true;
    }

    private void leaveSide(War war, Faction ally) {
        if (war.attackAllies.remove(ally.id) || war.defendAllies.remove(ally.id)) {
            realm().touch();
            server.sync.markWars();
            server.sync.markSieges();
            tell(war, "ally_left_war", Tone.INFO, ally.name);
            server.tell(ally, "ally_left_war", Tone.INFO, ally.name);
        }
    }

    void allianceEnded(Faction first, Faction second) {
        for (War war : List.copyOf(realm().wars.values())) {
            if (war.leads(first.id) && war.allies(first.id).contains(second.id)) {
                leaveSide(war, second);
            }
            if (war.leads(second.id) && war.allies(second.id).contains(first.id)) {
                leaveSide(war, first);
            }
            if (war.leads(first.id)) {
                server.mail.settle(second, Letter.Kind.WAR_CALL, war.id, Letter.Status.CLOSED);
            }
            if (war.leads(second.id)) {
                server.mail.settle(first, Letter.Kind.WAR_CALL, war.id, Letter.Status.CLOSED);
            }
        }
    }

    public boolean guardsTable(Actor actor, Site table) {
        Faction owner = server.territory.tableOwner(table);
        if (owner == null || actor.bypass()) {
            return false;
        }
        UUID own = realm().factionId(actor.persona());
        if (owner.id.equals(own)) {
            if (!owner.permits(actor.persona(), Permission.EDIT_FACTION)) {
                return !server.sync.deny(actor, "no_permission");
            }
            return atWar(owner.id) && !server.sync.deny(actor, "table_locked");
        }
        for (Siege siege : realm().siegesOf(owner.id)) {
            War war = realm().wars.get(siege.war);
            UUID side = server.conflict.side(siege, own);
            if (war == null || !siege.active(server.port.ticks()) || side == null || side.equals(owner.id)) {
                continue;
            }
            int left = server.rules.tableStrength.get() - ++owner.tableDamage;
            realm().touch();
            if (left > 0) {
                server.sync.markSieges();
                if (server.rules.broadcast.get()) {
                    server.tellEveryone("table_damaged", Tone.WAR, owner.name, left);
                } else {
                    tell(war, "table_damaged", Tone.WAR, owner.name, left);
                }
                return true;
            }
            win(war, realm().faction(side), owner, "war_table_broken", true);
            return false;
        }
        return !server.sync.deny(actor, "table_protected", owner.name);
    }

    void forfeit(War war, Faction winner, Faction loser) {
        win(war, winner, loser, "war_forfeited", false);
    }

    private void win(War war, Faction winner, Faction loser, String key, boolean conquered) {
        boolean attackers = war.attacker.equals(winner.id);
        winner.wins++;
        loser.losses++;
        loser.tableDamage = 0;
        loser.shieldUntil = server.port.now() + server.rules.lossShield.get() * MINUTE;
        Site table = loser.table;
        var prize = !conquered || table == null ? List.<ChunkRef>of() : realm().claims.land(loser.id).stream()
            .filter(chunk -> chunk.within(table.chunk(), server.rules.defeatRadius.get())).toList();
        for (Siege siege : List.copyOf(realm().sieges.values())) {
            if (siege.war.equals(war.id)) {
                server.conflict.close(siege, siege.attacker.equals(winner.id) ? Siege.Outcome.ATTACKERS : Siege.Outcome.DEFENDERS);
            }
        }
        end(war, attackers ? War.Outcome.ATTACKERS : War.Outcome.DEFENDERS, key, winner.name, loser.name);
        if (conquered) {
            loser.table = null;
            if (server.rules.defeat.get() == Rules.Defeat.COLLAPSE) {
                server.membership.dissolve(loser, "collapsed", false);
            }
            for (ChunkRef chunk : prize) {
                if (realm().claims.count(winner.id) < server.territory.claimLimit(winner)) {
                    server.territory.set(chunk, new Claim(winner.id, false));
                }
            }
            if (table != null && realm().faction(loser.id) != null) {
                server.territory.uproot(loser, table, 0);
            }
        }
        for (Faction side : List.of(winner, loser)) {
            if (realm().faction(side.id) != null) {
                server.sync.card(side);
                server.sync.markSelf(side.id);
            }
        }
    }

    void end(War war, War.Outcome outcome, String key, Object... args) {
        for (Siege siege : List.copyOf(realm().sieges.values())) {
            if (siege.war.equals(war.id)) {
                server.conflict.close(siege, Siege.Outcome.CANCELLED);
            }
        }
        realm().warLog.addFirst(new WarRecord(war.id, outcome, war.attacker, name(war.attacker), war.defender, name(war.defender), war.reason,
            war.attackWins, war.defenseWins, war.declaredAt, server.port.now()));
        while (realm().warLog.size() > Realm.LOG_LIMIT) {
            realm().warLog.removeLast();
        }
        if (outcome != War.Outcome.DENIED) {
            realm().cooldowns.put(cooldown(war.attacker, war.defender), server.port.now() + server.rules.cooldown.get() * MINUTE);
        }
        Tone tone = outcome == War.Outcome.ATTACKERS || outcome == War.Outcome.DEFENDERS ? Tone.WAR : Tone.INFO;
        news(war, key, args);
        if (server.rules.broadcast.get() && outcome != War.Outcome.DENIED) {
            server.tellEveryone(key, tone, args);
        } else {
            tell(war, key, tone, args);
        }
        remove(war);
        server.sync.markWarLog();
    }

    private void remove(War war) {
        realm().wars.remove(war.id);
        realm().cooldowns.keySet().removeIf(entry -> entry.startsWith("call>" + war.id));
        realm().touch();
        server.mail.settleEverywhere(war.id);
        server.sync.markWars();
        server.sync.markSieges();
    }

    void disbanded(Faction faction) {
        for (War war : List.copyOf(realm().wars.values())) {
            if (war.leads(faction.id)) {
                end(war, war.stage == War.Stage.REVIEW ? War.Outcome.DENIED : War.Outcome.ENDED, "war_ended", name(war.attacker), name(war.defender));
            } else {
                leaveSide(war, faction);
            }
        }
    }

    void second() {
        if (realm().wars.isEmpty()) {
            return;
        }
        server.mail.expire();
        long limit = server.rules.warDays.get() * DAY;
        for (War war : List.copyOf(realm().wars.values())) {
            if (limit > 0 && war.stage == War.Stage.ACTIVE && server.port.now() - war.startedAt > limit
                && realm().sieges.values().stream().noneMatch(siege -> siege.war.equals(war.id))) {
                end(war, War.Outcome.PEACE, "war_expired", name(war.attacker), name(war.defender));
            }
        }
    }

    private String name(UUID faction) {
        Faction found = realm().faction(faction);
        return found == null ? "?" : found.name;
    }

    private void tell(War war, String key, Tone tone, Object... args) {
        for (UUID member : war.everyone()) {
            Faction faction = realm().faction(member);
            if (faction != null) {
                server.tell(faction, key, tone, args);
            }
        }
    }

    private void news(War war, String key, Object... args) {
        for (UUID member : war.everyone()) {
            Faction faction = realm().faction(member);
            if (faction != null) {
                server.mail.news(faction, key, args);
            }
        }
    }
}
