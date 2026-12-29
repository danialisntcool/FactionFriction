package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.AdminAction;
import me.danialisntcool.factionfriction.core.net.ToServer.AllyAction;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;
import me.danialisntcool.factionfriction.core.net.ToServer.WarAction;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.core.war.War;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class WarTest {
    private static final long MINUTE = 60_000L;
    private static final Site CAMP = new Site(FakePort.WORLD, 24, 64, 8);

    private final FakePort port = new FakePort();
    private final Rules rules = new Rules();
    private FactionServer server;
    private Actor ada;
    private Actor bea;
    private Actor cy;
    private Actor dov;
    private Faction iron;
    private Faction red;
    private Faction grey;

    @BeforeEach
    void open() {
        server = new FactionServer(port, rules, new Realm());
        rules.newShield.accept("0");
        rules.prepSeconds.accept("0");
        ada = port.join("Ada", 0, 0);
        bea = port.join("Bea", 2, 0);
        cy = port.join("Cy", 40, 40);
        dov = port.join("Dov", 60, 60);
        iron = found(ada, "Iron Pact");
        red = found(bea, "Red Dawn");
        grey = found(cy, "Grey Tide");
    }

    private Faction found(Actor actor, String name) {
        return server.membership.create(actor, port.table(actor), name, "", 0x336699, new byte[0]);
    }

    private void ally(Actor first, Faction own, Actor second, Faction other) {
        assertTrue(server.alliances.change(first, other.id, AllyAction.OFFER));
        assertTrue(server.alliances.change(second, own.id, AllyAction.ACCEPT));
    }

    private War war() {
        assertTrue(server.wars.declare(ada, red.id, "They burned our bridge"));
        return server.wars.between(iron.id, red.id);
    }

    private Letter letter(Faction faction, Letter.Kind kind) {
        return faction.inbox.stream().filter(entry -> entry.kind == kind).findFirst().orElse(null);
    }

    private void besiege() {
        port.camps.add(CAMP);
        server.conflict.campPlaced(ada, CAMP);
        assertNotNull(server.realm.siegeAt(CAMP));
        port.ticks += 20;
        server.tick();
    }

    @Test
    void aFactionIsFoundedAtItsTable() {
        var site = new Site(FakePort.WORLD, 968, 64, 968);
        assertNull(server.membership.create(dov, site, "Lone Star", "", 1, new byte[0]));
        assertTrue(port.notices(dov).contains("table_needed"));
        port.tables.add(site);
        server.territory.useTable(dov, site);
        assertEquals(site, port.last(dov, ToClient.Settle.class).table());
        Faction lone = server.membership.create(dov, site, "Lone Star", "", 1, new byte[0]);
        assertEquals(site, lone.table);
        assertEquals(lone.id, server.realm.claims.owner(site.chunk()));
        server.territory.useTable(ada, site);
        assertTrue(port.notices(ada).contains("table_foreign"));
        assertNull(server.membership.create(port.join("Eve", 60, 60), site, "Thieves", "", 1, new byte[0]));
    }

    @Test
    void aWarNeedsAReasonAndASiegeNeedsAWar() {
        port.camps.add(CAMP);
        assertFalse(server.conflict.canPlace(ada, CAMP));
        assertTrue(port.notices(ada).contains("no_war"));
        assertFalse(server.wars.declare(ada, red.id, "  no "));
        assertFalse(server.wars.declare(ada, iron.id, "A good reason"));
        War war = war();
        assertEquals(War.Stage.ACTIVE, war.stage);
        assertFalse(server.wars.declare(bea, iron.id, "The other way round"));
        assertEquals("They burned our bridge", letter(red, Letter.Kind.WAR).text);
        assertTrue(port.notices(cy).contains("war_declared"));
        assertTrue(server.conflict.canPlace(ada, CAMP));
    }

    @Test
    void operatorsApproveWarsWhenAsked() {
        rules.approval.accept("true");
        War war = war();
        assertEquals(War.Stage.REVIEW, war.stage);
        assertFalse(server.conflict.canPlace(ada, CAMP));
        assertNull(letter(red, Letter.Kind.WAR));
        assertFalse(server.admin.run(dov, ToServer.Admin.of(AdminAction.APPROVE_WAR, war.id)));
        dov = port.operator(dov);
        assertTrue(server.admin.run(dov, ToServer.Admin.of(AdminAction.APPROVE_WAR, war.id)));
        assertEquals(War.Stage.ACTIVE, war.stage);
        assertTrue(server.admin.run(dov, ToServer.Admin.of(AdminAction.END_WAR, war.id)));
        assertTrue(server.realm.wars.isEmpty());
        rules.cooldown.accept("0");
        server.realm.cooldowns.clear();
        War again = war();
        assertTrue(server.admin.run(dov, ToServer.Admin.of(AdminAction.DENY_WAR, again.id)));
        assertEquals(War.Outcome.DENIED, server.realm.warLog.getFirst().outcome());
        assertEquals(3, port.audit.size());
    }

    @Test
    void breakingTheFactionTableWinsTheWar() {
        war();
        Site table = red.table;
        assertTrue(server.wars.guardsTable(ada, table));
        assertTrue(port.notices(ada).contains("table_protected"));
        assertTrue(server.wars.guardsTable(bea, table));
        assertTrue(port.notices(bea).contains("table_locked"));
        besiege();
        assertTrue(server.realm.siegeAt(CAMP).inBreach(table.chunk()));
        assertTrue(server.conflict.capital(server.realm.siegeAt(CAMP)));
        assertTrue(server.wars.guardsTable(cy, table));
        for (int left = 4; left > 0; left--) {
            assertTrue(server.wars.guardsTable(ada, table));
            assertEquals(List.of("Red Dawn", Integer.toString(left)), port.last(cy, ToClient.Notice.class).args());
        }
        assertFalse(server.wars.guardsTable(ada, table));
        assertNull(server.realm.faction(red.id));
        assertEquals(1, iron.wins);
        assertEquals(iron.id, server.realm.claims.owner(table.chunk()));
        assertTrue(server.realm.wars.isEmpty());
        assertTrue(server.realm.sieges.isEmpty());
        assertEquals(War.Outcome.ATTACKERS, server.realm.warLog.getFirst().outcome());
    }

    @Test
    void pointsAloneNeverTakeTheTableChunk() {
        rules.goal.accept("1");
        rules.siegeSeconds.accept("30");
        war();
        besiege();
        server.conflict.killed(port.actor(ada.account()), port.actor(bea.account()));
        assertNotNull(server.realm.siegeAt(CAMP));
        for (int i = 0; i < 31 * 20; i++) {
            port.ticks++;
            server.tick();
        }
        assertNull(server.realm.siegeAt(CAMP));
        assertEquals(red.id, server.realm.claims.owner(red.table.chunk()));
        assertFalse(server.realm.wars.isEmpty());
    }

    @Test
    void aLostTableCanCostLandInsteadOfTheFaction() {
        rules.defeat.accept("CAPTURE");
        rules.defeatRadius.accept("1");
        rules.tableStrength.accept("1");
        server.territory.change(bea, LandAction.CLAIM, FakePort.WORLD, List.of(ChunkRef.pack(3, 0), ChunkRef.pack(9, 0)));
        war();
        besiege();
        assertFalse(server.wars.guardsTable(ada, red.table));
        assertNotNull(server.realm.faction(red.id));
        assertNull(red.table);
        assertEquals(iron.id, server.realm.claims.owner(new ChunkRef(FakePort.WORLD, 3, 0)));
        assertEquals(red.id, server.realm.claims.owner(new ChunkRef(FakePort.WORLD, 9, 0)));
        assertTrue(red.shieldUntil > port.now);
        port.now += 5 * MINUTE;
        seconds(1);
        assertEquals(new ChunkRef(FakePort.WORLD, 9, 0), red.table.chunk());
    }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            port.ticks += 20;
            port.now += 1000;
            server.tick();
        }
    }

    private void later(long millis) {
        for (long end = port.now + millis; port.now < end; ) {
            port.now = Math.min(end, port.now + 1000);
            port.ticks += 20;
            if (end - port.now < 3000 || port.now % 600_000 < 1000) {
                server.tick();
            }
        }
    }

    private Siege battle() {
        server.territory.change(bea, LandAction.CLAIM, FakePort.WORLD, List.of(ChunkRef.pack(1, 1)));
        port.move(ada, 0, 1);
        ada = port.actor(ada.account());
        war();
        var camp = new Site(FakePort.WORLD, 8, 64, 24);
        port.camps.add(camp);
        server.conflict.campPlaced(ada, camp);
        seconds(1);
        return server.realm.siegeAt(camp);
    }

    @Test
    void aSiegePausesUntilTheMissingSideReturns() {
        Siege siege = battle();
        long left = siege.endsAt - port.ticks;
        port.actors.remove(bea.account());
        seconds(59);
        assertFalse(siege.paused());
        seconds(3);
        assertEquals(red.id, siege.awaited);
        assertFalse(siege.active(port.ticks));
        assertTrue(port.notices(ada).contains("siege_paused"));
        assertEquals("siege_paused", red.inbox.getFirst().title);
        long rest = siege.endsAt - siege.pausedAt;
        assertTrue(rest <= left - 59 * 20);
        later(20 * 60 * MINUTE);
        assertTrue(siege.paused());
        port.put(bea);
        seconds(1);
        assertFalse(siege.paused());
        assertEquals(rest, siege.endsAt - port.ticks);
        assertTrue(port.notices(ada).contains("siege_resumed"));
    }

    @Test
    void leavingAgainNeverStartsANewTimer() {
        Siege siege = battle();
        port.actors.remove(bea.account());
        seconds(62);
        assertTrue(siege.paused());
        port.put(bea);
        seconds(2);
        port.actors.remove(bea.account());
        seconds(120);
        assertFalse(siege.paused());
        seconds(rules.siegeSeconds.get());
        assertFalse(server.realm.sieges.containsKey(siege.id));
    }

    @Test
    void aSideThatStaysAwayLosesTheSiege() {
        Siege siege = battle();
        port.actors.remove(bea.account());
        seconds(62);
        later(24 * 60 * MINUTE);
        assertFalse(server.realm.sieges.containsKey(siege.id));
        assertEquals(iron.id, server.realm.claims.owner(siege.target));
        assertTrue(port.notices(ada).contains("defenders_absent"));
        assertNotNull(server.realm.faction(red.id));
        assertFalse(server.realm.wars.isEmpty());
    }

    @Test
    void attackersLoseWhenTheyStayAwayToo() {
        Siege siege = battle();
        port.actors.remove(ada.account());
        seconds(62);
        assertEquals(iron.id, siege.awaited);
        later(24 * 60 * MINUTE);
        assertFalse(server.realm.sieges.containsKey(siege.id));
        assertEquals(red.id, server.realm.claims.owner(siege.target));
        assertTrue(port.notices(bea).contains("attackers_absent"));
    }

    @Test
    void abandoningTheTableChunkLosesTheWarButNotTheFaction() {
        war();
        besiege();
        port.actors.remove(bea.account());
        seconds(62);
        later(24 * 60 * MINUTE);
        assertTrue(server.realm.wars.isEmpty());
        assertEquals(1, iron.wins);
        assertNotNull(red.table);
        assertTrue(port.notices(ada).contains("war_forfeited"));
    }

    @Test
    void aPauseIsNotLostWhileTheOtherSideSleeps() {
        Siege siege = battle();
        port.actors.remove(bea.account());
        seconds(62);
        port.actors.remove(ada.account());
        later(10 * 60 * MINUTE);
        port.put(bea);
        seconds(1);
        assertEquals(iron.id, siege.awaited);
        assertEquals(24 * 60 * MINUTE, siege.returnBy - port.now);
        port.actors.remove(bea.account());
        later(60 * MINUTE);
        port.put(ada);
        seconds(1);
        assertEquals(red.id, siege.awaited);
        assertTrue(siege.returnBy - port.now <= 14 * 60 * MINUTE);
        port.put(bea);
        seconds(1);
        assertFalse(siege.paused());
    }

    @Test
    void halfTheMembersMustReturnUntilTheTimerEnds() {
        for (String name : List.of("Eve", "Fay", "Gil")) {
            Actor recruit = port.join(name, 2, 0);
            server.membership.invite(bea, name);
            assertTrue(server.membership.answer(recruit, red.id, true));
        }
        Siege siege = battle();
        for (Actor member : List.copyOf(port.actors.values())) {
            if (red.members.containsKey(member.persona())) {
                port.actors.remove(member.account());
            }
        }
        seconds(62);
        port.put(bea);
        seconds(5);
        assertTrue(siege.paused());
        port.join("Eve", 2, 0);
        seconds(1);
        assertFalse(siege.paused());
    }

    @Test
    void whoeverIsOnlineAtTheEndOfTheTimerFightsOn() {
        for (String name : List.of("Eve", "Fay", "Gil")) {
            Actor recruit = port.join(name, 2, 0);
            server.membership.invite(bea, name);
            assertTrue(server.membership.answer(recruit, red.id, true));
        }
        Siege siege = battle();
        for (Actor member : List.copyOf(port.actors.values())) {
            if (red.members.containsKey(member.persona())) {
                port.actors.remove(member.account());
            }
        }
        seconds(62);
        port.put(bea);
        later(siege.returnBy - port.now - 2000);
        assertTrue(siege.paused());
        seconds(3);
        assertFalse(siege.paused());
        assertTrue(server.realm.sieges.containsKey(siege.id));
    }

    @Test
    void timersDoNotRunWhileTheServerIsOff(@TempDir Path folder) throws Exception {
        Siege siege = battle();
        port.actors.remove(bea.account());
        seconds(62);
        long left = siege.returnBy - port.now;
        server.stopping();
        var store = new StateStore(folder.resolve("state.json"));
        store.save(server.realm);
        port.now += 9 * 24 * 60 * MINUTE;
        Realm loaded = store.load();
        assertEquals(StateStore.toJson(server.realm), StateStore.toJson(loaded));
        server = new FactionServer(port, rules, loaded);
        server.start();
        Siege kept = loaded.sieges.get(siege.id);
        assertEquals(left, kept.returnBy - port.now);
        seconds(120);
        assertTrue(kept.paused());
        assertEquals(3, loaded.factions.size());
    }

    @Test
    void aMovedTableMustBePlacedOrGoesBack() {
        Site home = red.table;
        assertFalse(server.wars.guardsTable(bea, home));
        server.territory.tableRemoved(home, 2);
        port.tables.remove(home);
        assertNull(red.table);
        assertEquals(0, server.territory.change(bea, LandAction.UNCLAIM, FakePort.WORLD, List.of(home.chunk().packed())));
        port.now += 4 * MINUTE;
        seconds(1);
        assertNull(red.table);
        port.now += MINUTE;
        seconds(1);
        assertEquals(home, red.table);
        assertTrue(port.tables.contains(home));
        assertTrue(port.notices(bea).contains("table_returned"));
        server.territory.tableRemoved(home, 2);
        bea = port.move(bea, 3, 0);
        var next = new Site(FakePort.WORLD, 56, 64, 8);
        assertTrue(server.territory.canPlaceTable(bea, next));
        server.territory.tablePlaced(bea, next);
        assertEquals(next, red.table);
        port.now += 10 * MINUTE;
        seconds(1);
        assertEquals(next, red.table);
    }

    @Test
    void aWarSendsAMovingTableHome() {
        Site home = red.table;
        server.territory.tableRemoved(home, 0);
        war();
        seconds(1);
        assertEquals(home, red.table);
    }

    @Test
    void emptyFactionsAreClearedAfterAWeek() {
        port.actors.remove(bea.account());
        later(6 * 24 * 60 * MINUTE);
        seconds(61);
        assertNotNull(server.realm.faction(red.id));
        later(24 * 60 * MINUTE);
        seconds(61);
        assertNull(server.realm.faction(red.id));
        assertNotNull(server.realm.faction(iron.id));
        assertEquals(0, server.realm.claims.count(red.id));
        port.put(bea);
        server.handle(bea.account(), new ToServer.Hello(1));
        assertTrue(port.notices(bea).contains("faction_inactive"));
    }

    @Test
    void factionChatStaysInTheFaction() {
        server.membership.invite(ada, "Dov");
        assertTrue(server.membership.answer(dov, iron.id, true));
        assertTrue(server.comms.say(ada, "Meet at the \u00a7cbridge\n"));
        assertEquals("Meet at the cbridge", port.last(dov, ToClient.Talk.class).text());
        assertNotNull(port.last(ada, ToClient.Talk.class));
        assertNull(port.last(bea, ToClient.Talk.class));
        assertFalse(server.comms.say(ada, "   "));
        assertTrue(server.comms.toggle(dov));
        assertTrue(server.comms.tuned(dov.account()));
        server.membership.kick(ada, dov.persona());
        assertFalse(server.comms.say(dov, "Still a secret"));
        assertFalse(server.comms.tuned(dov.account()));
        rules.factionChat.accept("false");
        assertFalse(server.comms.toggle(ada));
    }

    @Test
    void aRallyShowsTheWay() {
        assertFalse(server.comms.rally(ada));
        assertTrue(port.notices(ada).contains("rally_nobody"));
        server.membership.invite(ada, "Dov");
        assertTrue(server.membership.answer(dov, iron.id, true));
        server.handle(ada.account(), ToServer.decode(ToServer.encode(new ToServer.Rally())));
        var call = port.last(dov, ToClient.Rally.class);
        assertEquals("Ada", call.name());
        assertEquals(new ChunkRef(FakePort.WORLD, 0, 0), call.place().chunk());
        assertNull(port.last(bea, ToClient.Rally.class));
        assertFalse(server.comms.rally(ada));
        port.now += 10_000;
        assertTrue(server.comms.rally(ada));
    }

    @Test
    void alliancesFightOnlyAfterTheyAccept() {
        ally(ada, iron, cy, grey);
        assertFalse(server.wars.declare(ada, grey.id, "Betrayal"));
        War war = war();
        Letter call = letter(grey, Letter.Kind.WAR_CALL);
        assertEquals(Letter.Status.OPEN, call.status);
        besiege();
        cy = port.move(cy, 2, 0);
        server.conflict.killed(cy, bea);
        assertEquals(0, server.realm.siegeAt(CAMP).attackScore);
        assertTrue(server.mail.answer(cy, call.id, true));
        assertEquals(Letter.Status.ACCEPTED, call.status);
        assertEquals(iron.id, war.side(grey.id));
        assertTrue(server.protection.mayHurt(cy, bea));
        server.conflict.killed(cy, bea);
        assertEquals(1, server.realm.siegeAt(CAMP).attackScore);
        assertFalse(server.mail.answer(cy, call.id, false));
        assertTrue(server.alliances.change(cy, iron.id, AllyAction.END));
        assertNull(war.side(grey.id));
    }

    @Test
    void anAllianceCanRefuseAndBeAskedAgain() {
        ally(ada, iron, cy, grey);
        War war = war();
        assertTrue(server.mail.answer(cy, letter(grey, Letter.Kind.WAR_CALL).id, false));
        assertNull(war.side(grey.id));
        assertTrue(port.notices(ada).contains("call_declined"));
        assertTrue(server.wars.order(ada, war.id, WarAction.CALL_ALLIES));
        assertFalse(server.wars.order(ada, war.id, WarAction.CALL_ALLIES));
        assertEquals(Letter.Status.OPEN, letter(grey, Letter.Kind.WAR_CALL).status);
    }

    @Test
    void warsEndWithPeaceOrSurrender() {
        War war = war();
        assertFalse(server.membership.disband(ada, "Iron Pact"));
        assertTrue(server.wars.order(ada, war.id, WarAction.OFFER_PEACE));
        assertTrue(server.mail.answer(bea, letter(red, Letter.Kind.PEACE).id, false));
        assertNull(war.peaceOffer);
        assertTrue(server.wars.order(bea, war.id, WarAction.OFFER_PEACE));
        assertTrue(server.wars.order(ada, war.id, WarAction.OFFER_PEACE));
        assertEquals(War.Outcome.PEACE, server.realm.warLog.getFirst().outcome());
        assertEquals(Letter.Status.ACCEPTED, letter(iron, Letter.Kind.PEACE).status);
        assertFalse(server.wars.declare(ada, red.id, "Not again so soon"));
        server.realm.cooldowns.clear();
        war = war();
        assertTrue(server.wars.order(bea, war.id, WarAction.SURRENDER));
        assertEquals(1, iron.wins);
        assertEquals(1, red.losses);
        assertNotNull(red.table);
    }

    @Test
    void messagesReachTheRightPeople() {
        server.membership.invite(ada, "Dov");
        assertTrue(server.membership.answer(dov, iron.id, true));
        assertFalse(server.mail.write(dov, null, "Hi", "Not allowed"));
        assertTrue(server.mail.write(ada, null, "Meeting", "Tonight\r\n\r\n\r\n\r\nat the table"));
        assertEquals("Tonight\n\nat the table", iron.inbox.getFirst().text);
        assertFalse(server.mail.write(ada, red.id, "Too", "Fast"));
        port.ticks += 200;
        assertTrue(server.mail.write(ada, red.id, "Trade", "Iron for grain?"));
        assertEquals("Trade", red.inbox.getFirst().title);
        assertEquals(red.id, iron.inbox.getFirst().to);
        assertTrue(port.notices(bea).contains("mail_message"));
        UUID id = red.inbox.getFirst().id;
        server.mail.read(bea, id);
        assertTrue(port.last(bea, ToClient.Mail.class).letters().get(0).read());
        assertTrue(server.mail.delete(bea, id));
        assertFalse(server.mail.delete(bea, id));
        rules.inboxLimit.accept("10");
        for (int i = 0; i < 15; i++) {
            server.mail.news(red, "member_joined", "Someone", "Red Dawn");
        }
        assertEquals(10, red.inbox.size());
    }

    @Test
    void adminsManageFactions() {
        dov = port.operator(dov);
        int limit = server.territory.claimLimit(red);
        assertTrue(server.admin.run(dov, new ToServer.Admin(AdminAction.BONUS_LAND, red.id, null, "", "", 25)));
        assertEquals(limit + 25, server.territory.claimLimit(red));
        assertTrue(server.admin.run(dov, new ToServer.Admin(AdminAction.RENAME, red.id, null, "Red Dusk", "", 0)));
        assertFalse(server.admin.run(dov, new ToServer.Admin(AdminAction.RENAME, red.id, null, "Iron Pact", "", 0)));
        assertTrue(server.admin.run(dov, new ToServer.Admin(AdminAction.SHIELD, red.id, null, "", "", 30)));
        assertFalse(server.wars.declare(ada, red.id, "While they are protected"));
        assertTrue(server.admin.land(dov, grey.id, FakePort.WORLD, List.of(ChunkRef.pack(0, 0), ChunkRef.pack(30, 30))));
        assertEquals(grey.id, server.realm.claims.owner(new ChunkRef(FakePort.WORLD, 0, 0)));
        assertFalse(server.admin.land(ada, null, FakePort.WORLD, List.of(ChunkRef.pack(30, 30))));
        assertTrue(server.admin.run(dov, new ToServer.Admin(AdminAction.BROADCAST, null, null, "Restart", "In five minutes", 0)));
        assertEquals(Letter.Kind.SERVER, grey.inbox.getFirst().kind);
        assertTrue(server.admin.run(dov, ToServer.Admin.of(AdminAction.BYPASS, null)));
        assertTrue(port.last(dov, ToClient.RuleSet.class).bypass());
        assertTrue(server.admin.run(dov, ToServer.Admin.of(AdminAction.DISBAND, grey.id)));
        assertNull(server.realm.faction(grey.id));
    }

    @Test
    void warsAndMessagesSurviveARestart(@TempDir Path folder) throws Exception {
        ally(ada, iron, cy, grey);
        War war = war();
        server.mail.answer(cy, letter(grey, Letter.Kind.WAR_CALL).id, true);
        server.wars.order(ada, war.id, WarAction.OFFER_PEACE);
        besiege();
        server.mail.write(ada, red.id, "Terms", "Line one\nLine two");
        var store = new StateStore(folder.resolve("state.json"));
        store.save(server.realm);
        Realm loaded = store.load();
        assertEquals(StateStore.toJson(server.realm), StateStore.toJson(loaded));
        assertEquals(iron.id, loaded.wars.get(war.id).side(grey.id));
        assertEquals("Line one\nLine two", loaded.faction(red.id).inbox.getFirst().text);
        assertEquals(war.id, loaded.siegeAt(CAMP).war);
    }

    @Test
    void savesFromTheFirstReleaseStillLoad() {
        var json = StateStore.toJson(server.realm);
        json.remove("wars");
        json.remove("warLog");
        json.remove("heartbeat");
        json.remove("retired");
        for (var element : json.getAsJsonArray("factions")) {
            for (String key : List.of("inbox", "bonusLand", "tableDamage", "activeAt")) {
                element.getAsJsonObject().remove(key);
            }
            for (var rank : element.getAsJsonObject().getAsJsonArray("ranks")) {
                rank.getAsJsonObject().addProperty("permissions", rank.getAsJsonObject().get("permissions").getAsInt() & 0x1FFF);
            }
        }
        Realm loaded = StateStore.fromJson(json);
        assertEquals(3, loaded.factions.size());
        assertTrue(loaded.faction(iron.id).permits(ada.persona(), Permission.MESSAGES));
    }
}
