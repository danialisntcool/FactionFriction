package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.LandAction;
import me.danialisntcool.factionfriction.core.net.ToServer.PactAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class FactionServerTest {
    private final FakePort port = new FakePort();
    private final Rules rules = new Rules();
    private FactionServer server;
    private Actor ada;
    private Actor bea;
    private Actor cy;

    @BeforeEach
    void open() {
        server = new FactionServer(port, rules, new Realm());
        rules.newShield.accept("0");
        ada = port.join("Ada", 0, 0);
        bea = port.join("Bea", 1, 0);
        cy = port.join("Cy", 40, 40);
    }

    private Faction found(Actor actor, String name) {
        return server.membership.create(actor, name, "", 0x336699, new byte[0]);
    }

    private static ChunkRef at(int x, int z) {
        return new ChunkRef(FakePort.WORLD, x, z);
    }

    private int claim(Actor actor, int... coordinates) {
        var chunks = IntStream.range(0, coordinates.length / 2).mapToObj(i -> ChunkRef.pack(coordinates[i * 2], coordinates[i * 2 + 1])).toList();
        return server.territory.change(actor, LandAction.CLAIM, FakePort.WORLD, chunks);
    }

    private void seconds(int count) {
        for (int i = 0; i < count * 20; i++) {
            port.ticks++;
            server.tick();
        }
    }

    private void enlist(Actor leader, Actor recruit, Faction faction) {
        assertTrue(server.membership.invite(leader, recruit.name()));
        assertTrue(server.membership.answer(recruit, faction.id, true));
    }

    private Site siege() {
        found(ada, "Iron Pact");
        found(bea, "Red Dawn");
        assertEquals(1, claim(ada, 0, 0));
        assertEquals(1, claim(bea, 1, 0));
        ada = port.move(ada, 0, 0);
        bea = port.move(bea, 1, 0);
        var camp = new Site(FakePort.WORLD, 8, 64, 8);
        port.camps.add(camp);
        server.conflict.campPlaced(ada, camp);
        return camp;
    }

    @Test
    void foundsWithStandardRanksAndAcronym() {
        Faction faction = found(ada, "Iron Pact");
        assertEquals("IP", faction.tag);
        assertEquals(List.of("Founder", "Co-Founder", "Military", "Civilian"), faction.orderedRanks().stream().map(rank -> rank.name).toList());
        assertEquals(Rank.Kind.FOUNDER, faction.rankOf(ada.persona()).kind);
        assertNull(found(ada, "Second One"));
        assertNull(found(bea, "iron pact"));
        assertNull(found(bea, "x"));
        assertEquals("IP2", found(bea, "Ivory Port").tag);
    }

    @Test
    void onlyCivilianAndCustomRanksCanBeEdited() {
        Faction faction = found(ada, "Iron Pact");
        var military = faction.standard(Rank.Kind.MILITARY);
        var civilian = faction.standard(Rank.Kind.CIVILIAN);
        assertFalse(server.membership.saveRank(ada, new ToServer.SaveRank(military.id, "Army", 1, 5, 1)));
        assertFalse(server.membership.deleteRank(ada, civilian.id));
        assertTrue(server.membership.saveRank(ada, new ToServer.SaveRank(civilian.id, "Settler", 1, 700, Permission.CLAIM.bit())));
        assertEquals(0, civilian.weight);
        assertEquals("Settler", civilian.name);
        assertTrue(server.membership.saveRank(ada, new ToServer.SaveRank(null, "Scout", 1, 5000, Permission.ALL)));
        Rank scout = faction.ranks.values().stream().filter(rank -> rank.name.equals("Scout")).findFirst().orElseThrow();
        assertEquals(Rank.CUSTOM_CEILING, scout.weight);
        enlist(ada, bea, faction);
        assertTrue(server.membership.assign(ada, bea.persona(), scout.id));
        assertTrue(server.membership.deleteRank(ada, scout.id));
        assertEquals(civilian, faction.rankOf(bea.persona()));
    }

    @Test
    void lowerRanksCannotEscalate() {
        Faction faction = found(ada, "Iron Pact");
        enlist(ada, bea, faction);
        enlist(ada, cy, faction);
        assertFalse(server.membership.kick(bea, cy.persona()));
        assertTrue(server.membership.assign(ada, bea.persona(), faction.standard(Rank.Kind.CO_FOUNDER).id));
        assertFalse(server.membership.assign(bea, cy.persona(), faction.standard(Rank.Kind.CO_FOUNDER).id));
        assertFalse(server.membership.assign(bea, cy.persona(), faction.standard(Rank.Kind.FOUNDER).id));
        assertFalse(server.membership.kick(bea, ada.persona()));
        assertFalse(server.membership.disband(bea, "Iron Pact"));
        assertTrue(server.membership.kick(bea, cy.persona()));
        assertNull(server.realm.factionOf(cy.persona()));
        assertTrue(server.membership.transfer(ada, bea.persona()));
        assertEquals(Rank.Kind.CO_FOUNDER, faction.rankOf(ada.persona()).kind);
    }

    @Test
    void invitesExpire() {
        Faction faction = found(ada, "Iron Pact");
        assertTrue(server.membership.invite(ada, "bea"));
        port.now += 16 * 60_000L;
        assertFalse(server.membership.answer(bea, faction.id, true));
    }

    @Test
    void claimsRespectLimitsOwnersAndReach() {
        rules.claimBase.accept("2");
        rules.claimPerMember.accept("0");
        rules.reach.accept("10");
        found(ada, "Iron Pact");
        assertEquals(0, claim(ada, 50, 0));
        assertEquals(2, claim(ada, 0, 0, 1, 0, 2, 0));
        found(bea, "Red Dawn");
        assertEquals(0, claim(bea, 0, 0));
        assertEquals(1, server.territory.change(ada, LandAction.UNCLAIM, FakePort.WORLD, List.of(ChunkRef.pack(0, 0), ChunkRef.pack(9, 9))));
        assertNull(server.realm.claims.owner(at(0, 0)));
    }

    @Test
    void connectedClaimsGrowFromTheSelection() {
        rules.connected.accept("true");
        found(ada, "Iron Pact");
        assertEquals(4, claim(ada, 3, 0, 2, 0, 1, 0, 0, 0));
        assertEquals(0, claim(ada, 9, 9));
    }

    @Test
    void forceLoadingFollowsLimitsAndPresence() {
        rules.forceBase.accept("1");
        rules.forcePerMember.accept("0");
        found(ada, "Iron Pact");
        claim(ada, 0, 0, 1, 0);
        assertEquals(1, server.territory.change(ada, LandAction.FORCE, FakePort.WORLD, List.of(ChunkRef.pack(0, 0), ChunkRef.pack(1, 0))));
        assertEquals(1, port.forced.size());
        seconds(1);
        port.actors.remove(ada.account());
        seconds(1);
        assertTrue(port.forced.isEmpty());
        port.put(ada);
        seconds(1);
        assertEquals(1, port.forced.size());
        server.territory.change(ada, LandAction.UNCLAIM, FakePort.WORLD, List.of(ChunkRef.pack(0, 0)));
        assertTrue(port.forced.isEmpty());
        assertEquals(0, server.realm.claims.forcedCount(server.realm.factionId(ada.persona())));
    }

    @Test
    void protectionFollowsRanksAndAllies() {
        Faction iron = found(ada, "Iron Pact");
        Faction red = found(bea, "Red Dawn");
        claim(ada, 0, 0);
        var land = at(0, 0);
        assertTrue(server.protection.allows(ada, land, Permission.BUILD));
        assertFalse(server.protection.allows(bea, land, Permission.INTERACT));
        assertFalse(server.protection.allows(null, land, Permission.BUILD));
        assertTrue(server.protection.allows(null, at(5, 5), Permission.BUILD));
        assertTrue(server.diplomacy.change(ada, red.id, PactAction.OFFER));
        assertFalse(server.realm.allied(iron.id, red.id));
        assertTrue(server.diplomacy.change(bea, iron.id, PactAction.ACCEPT));
        assertTrue(server.protection.allows(bea, land, Permission.INTERACT));
        assertFalse(server.protection.allows(bea, land, Permission.CONTAINERS));
        assertFalse(server.protection.mayHurt(ada, bea));
        enlist(ada, cy, iron);
        assertTrue(server.protection.allows(cy, land, Permission.BUILD));
        assertFalse(server.protection.allows(cy, land, Permission.CONTAINERS));
    }

    @Test
    void siegeRunsFromDeclarationToCapture() {
        rules.prepSeconds.accept("10");
        rules.goal.accept("2");
        rules.repeatKill.accept("5");
        Site camp = siege();
        var war = server.realm.siegeAt(camp);
        assertNotNull(war);
        assertFalse(server.protection.allows(ada, at(1, 0), Permission.BUILD));
        server.conflict.killed(ada, bea);
        assertEquals(0, war.attackScore);
        seconds(10);
        assertTrue(war.started);
        assertTrue(server.protection.allows(ada, at(1, 0), Permission.BUILD));
        assertTrue(server.protection.mayHurt(ada, bea));
        port.move(cy, 0, 1);
        assertFalse(server.protection.allows(port.actor(cy.account()), at(0, 1), Permission.BUILD));
        assertFalse(server.protection.mayHurt(port.actor(cy.account()), ada));
        server.conflict.killed(ada, bea);
        server.conflict.killed(ada, bea);
        assertEquals(1, war.attackScore);
        seconds(6);
        server.conflict.killed(ada, bea);
        assertNull(server.realm.siegeAt(camp));
        assertEquals(server.realm.factionId(ada.persona()), server.realm.claims.owner(at(1, 0)));
        assertFalse(port.camps.contains(camp));
        assertEquals(1, server.realm.log.size());
        assertTrue(server.realm.factionOf(bea.persona()).shieldUntil > port.now);
    }

    @Test
    void holdingTheTargetScoresUnlessContested() {
        rules.prepSeconds.accept("0");
        rules.holdSeconds.accept("5");
        Site camp = siege();
        var war = server.realm.siegeAt(camp);
        port.move(ada, 1, 0);
        seconds(20);
        assertEquals(0, war.attackScore);
        port.move(bea, 9, 9);
        seconds(5);
        assertEquals(1, war.attackScore);
    }

    @Test
    void defendersWinByBreakingTheCampOrOnATie() {
        rules.prepSeconds.accept("0");
        rules.campHealth.accept("2");
        rules.cooldown.accept("0");
        rules.lossShield.accept("0");
        Site camp = siege();
        assertFalse(server.conflict.campBroken(ada, camp));
        server.conflict.campBroken(bea, camp);
        assertNotNull(server.realm.siegeAt(camp));
        server.conflict.campBroken(bea, camp);
        assertNull(server.realm.siegeAt(camp));
        assertEquals(server.realm.factionId(bea.persona()), server.realm.claims.owner(at(1, 0)));
        rules.siegeSeconds.accept("10");
        rules.holdSeconds.accept("0");
        port.camps.add(camp);
        server.conflict.campPlaced(ada, camp);
        assertNotNull(server.realm.siegeAt(camp));
        seconds(11);
        assertNull(server.realm.siegeAt(camp));
        assertEquals(2, server.realm.factionOf(bea.persona()).wins);
    }

    @Test
    void losingTheCapitalCollapsesTheFaction() {
        rules.prepSeconds.accept("0");
        rules.goal.accept("1");
        found(ada, "Iron Pact");
        found(bea, "Red Dawn");
        claim(ada, 0, 0);
        claim(bea, 1, 0, 2, 0);
        server.territory.tablePlaced(bea, new Site(FakePort.WORLD, 20, 64, 4));
        var camp = new Site(FakePort.WORLD, 8, 64, 8);
        port.camps.add(camp);
        rules.capital.accept("LAST_STAND");
        assertFalse(server.conflict.canPlace(ada, camp));
        rules.capital.accept("COLLAPSE");
        server.conflict.campPlaced(ada, camp);
        server.conflict.killed(ada, bea);
        assertNull(server.realm.factionOf(bea.persona()));
        assertNull(server.realm.claims.owner(at(2, 0)));
        assertEquals(server.realm.factionId(ada.persona()), server.realm.claims.owner(at(1, 0)));
    }

    @Test
    void alliesFightForTheirSide() {
        rules.prepSeconds.accept("0");
        Site camp = siege();
        Faction third = found(cy, "Grey Tide");
        cy = port.move(cy, 1, 0);
        UUID iron = server.realm.factionId(ada.persona());
        server.diplomacy.change(cy, iron, PactAction.OFFER);
        server.diplomacy.change(ada, third.id, PactAction.ACCEPT);
        assertTrue(server.protection.mayHurt(cy, bea));
        server.conflict.killed(cy, bea);
        assertEquals(1, server.realm.siegeAt(camp).attackScore);
    }

    @Test
    void shieldsAndCooldownsBlockSieges() {
        rules.newShield.accept("60");
        found(ada, "Iron Pact");
        found(bea, "Red Dawn");
        claim(ada, 0, 0);
        claim(bea, 1, 0);
        var camp = new Site(FakePort.WORLD, 8, 64, 8);
        assertFalse(server.conflict.canPlace(ada, camp));
        assertTrue(port.notices(ada).contains("shielded"));
        port.now += 61 * 60_000L;
        assertTrue(server.conflict.canPlace(ada, camp));
    }

    @Test
    void profilesHoldSeparateMemberships() {
        Faction iron = found(ada, "Iron Pact");
        var other = port.put(new Actor(ada.account(), UUID.randomUUID(), "Ada", false, false, false, ada.chunk()));
        port.now += 5000;
        server.personaChanged(ada.account(), ada.persona());
        assertEquals(port.now, iron.members.get(ada.persona()).lastSeen);
        assertNull(server.realm.factionOf(other.persona()));
        assertNull(port.last(other, ToClient.Self.class).faction());
        assertNotNull(found(other, "Second Life"));
        port.put(ada);
        server.personaChanged(ada.account(), other.persona());
        assertEquals(iron.id, port.last(ada, ToClient.Self.class).faction());
    }

    @Test
    void repeatedGreetingsDoNotResendEverything() {
        server.handle(ada.account(), new ToServer.Hello(1));
        int first = port.inbox.get(ada.account()).size();
        server.handle(ada.account(), new ToServer.Hello(1));
        assertEquals(first, port.inbox.get(ada.account()).size());
        port.ticks += 40;
        server.handle(ada.account(), new ToServer.Hello(1));
        assertTrue(port.inbox.get(ada.account()).size() > first);
    }

    @Test
    void theLargestSelectionFitsInOnePacket() {
        assertFalse(rules.batch.accept("4096"));
        assertTrue(rules.batch.accept("4000"));
        var chunks = IntStream.range(0, 4000).mapToObj(i -> ChunkRef.pack(i, -i)).toList();
        assertTrue(ToServer.encode(new ToServer.Land(LandAction.CLAIM, "some_long_mod_name:some_long_dimension_name", chunks)).length < 32767);
    }

    @Test
    void operatorsChangeRulesLive() {
        assertFalse(server.setRule(ada, "claims.baseLimit", "5"));
        var admin = port.put(new Actor(ada.account(), ada.persona(), "Ada", true, false, false, ada.chunk()));
        assertFalse(server.setRule(admin, "claims.baseLimit", "-5"));
        assertTrue(server.setRule(admin, "claims.baseLimit", "5"));
        assertEquals(5, rules.claimBase.get());
    }

    @Test
    void hiddenLandIsNotSent() {
        rules.visibility.accept("OWN");
        found(ada, "Iron Pact");
        claim(ada, 0, 0);
        server.sync.flush();
        assertEquals(1, port.last(ada, ToClient.Region.class).cells().size());
        assertTrue(port.last(bea, ToClient.Region.class).cells().isEmpty());
    }

    @Test
    void stateSurvivesARestartAndADamagedFile(@TempDir Path folder) throws Exception {
        rules.prepSeconds.accept("60");
        Site camp = siege();
        server.territory.change(ada, LandAction.FORCE, FakePort.WORLD, List.of(ChunkRef.pack(0, 0)));
        server.realm.bindings.put(new UUID(1, 2), server.realm.factionId(ada.persona()));
        Path file = folder.resolve("state.json");
        var store = new StateStore(file);
        store.save(server.realm);
        store.save(server.realm);
        Realm loaded = store.load();
        assertEquals(StateStore.toJson(server.realm), StateStore.toJson(loaded));
        assertNotNull(loaded.siegeAt(camp));
        assertEquals(1, loaded.claims.forcedCount(server.realm.factionId(ada.persona())));
        Files.writeString(file, "{broken");
        assertEquals(2, store.load().factions.size());
    }
}
