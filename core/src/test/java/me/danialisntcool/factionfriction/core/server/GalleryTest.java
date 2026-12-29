package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.config.Rules;
import me.danialisntcool.factionfriction.core.flag.Layouts;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.AdminView;
import me.danialisntcool.factionfriction.core.ui.CampView;
import me.danialisntcool.factionfriction.core.ui.FactionSheet;
import me.danialisntcool.factionfriction.core.ui.FakeClient;
import me.danialisntcool.factionfriction.core.ui.FlagStudio;
import me.danialisntcool.factionfriction.core.ui.Hud;
import me.danialisntcool.factionfriction.core.ui.ImageCanvas;
import me.danialisntcool.factionfriction.core.ui.Keys;
import me.danialisntcool.factionfriction.core.ui.Letters;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.core.ui.SettleView;
import me.danialisntcool.factionfriction.core.ui.Ui;
import me.danialisntcool.factionfriction.core.ui.View;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class GalleryTest {
    private static final Path OUT = Path.of("build/gallery");

    private static final class World {
        final FakePort port = new FakePort();
        final Rules rules = new Rules();
        final FactionServer server = new FactionServer(port, rules, new Realm());
        final Actor ada = port.join("Ada", 1, 1);
        final Actor bea = port.join("Bea", 6, 2);
        final Actor cy = port.join("Cy", -7, -4);
        final Actor tamsin = port.join("Tamsin", 2, 1);
        final Actor quill = port.join("Quill", 1, 2);
        FakeClient client;
        ClientState state;

        World() {
            rules.newShield.accept("0");
            Faction iron = server.membership.create(ada, port.table(ada), "Ironwood Compact", "", 0x2F6E4F,
                FlagArt.encode(Layouts.NORDIC.paint(0x2F6E4F, 0xF1E6CC, 0xA33A2A)));
            server.membership.create(bea, port.table(bea), "Red Dawn", "", 0xB5402F, FlagArt.encode(Layouts.RAYS.paint(0xB5402F, 0xF0C35A, 0)));
            server.membership.create(cy, port.table(cy), "The Grey Tide Traders", "", 0x5B7C99,
                FlagArt.encode(Layouts.CHEVRON.paint(0xE8E4D8, 0x5B7C99, 0x26343F)));
            iron.motto = "Hold the river, keep the bridge";
            for (Actor guest : List.of(tamsin, quill)) {
                server.membership.invite(ada, guest.name());
                server.membership.answer(guest, iron.id, true);
            }
            server.membership.assign(ada, tamsin.persona(), iron.standard(Rank.Kind.MILITARY).id);
            server.membership.saveRank(ada, new ToServer.SaveRank(null, "Quartermaster", 0x7FA8C9, 420,
                Permission.mask(Permission.BUILD, Permission.CONTAINERS, Permission.CLAIM)));
            claim(ada, -2, -2, 4, 4);
            claim(bea, 5, 0, 9, 5);
            claim(cy, -10, -7, -5, -3);
            server.territory.change(ada, ToServer.LandAction.FORCE, FakePort.WORLD, List.of(ChunkRef.pack(0, 0), ChunkRef.pack(1, 0)));
            server.alliances.change(cy, iron.id, ToServer.AllyAction.OFFER);
            port.now = System.currentTimeMillis() - 3 * 3_600_000L;
            server.mail.write(bea, iron.id, "Border talks", "Your patrol crossed the river again last night. Keep to your side of the bridge and we can still settle this at the table.");
            server.mail.news(iron, "member_joined", "Quill", iron.name);
            port.now += 2 * 3_600_000L;
            server.mail.write(ada, null, "Night watch", "Two people on the wall until the war is over, please.");
            var osk = port.join("Osk", 20, 20);
            var friend = server.membership.create(osk, port.table(osk), "Harbor Guild", "", 0x4B4F9E,
                FlagArt.encode(Layouts.SALTIRE.paint(0x4B4F9E, 0xF1E6CC, 0)));
            server.alliances.change(osk, iron.id, ToServer.AllyAction.OFFER);
            server.alliances.change(ada, friend.id, ToServer.AllyAction.ACCEPT);
        }

        void claim(Actor actor, int x0, int z0, int x1, int z1) {
            var land = new ArrayList<Long>();
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    land.add(ChunkRef.pack(x, z));
                }
            }
            assertEquals(land.size() - 1, server.territory.change(actor, ToServer.LandAction.CLAIM, FakePort.WORLD, land));
        }

        World besiege() {
            port.move(ada, 4, 2);
            var camp = new Site(FakePort.WORLD, 72, 64, 40);
            port.camps.add(camp);
            rules.prepSeconds.accept("0");
            server.wars.declare(ada, server.realm.factionId(bea.persona()), "They burned the bridge over the river and took two of our horses.");
            server.conflict.campPlaced(port.actor(ada.account()), camp);
            var siege = server.realm.siegeAt(camp);
            siege.attackScore = 7;
            siege.defenseScore = 4;
            siege.campHealth = 3;
            port.ticks += 20 * 200;
            return this;
        }

        World connect(Actor viewer) {
            client = new FakeClient(viewer.account());
            var prefs = new Prefs();
            prefs.motion.accept("false");
            state = new ClientState(client, prefs);
            port.inbox.clear();
            server.sync.flush();
            server.joined(viewer.account());
            server.sync.flush();
            port.inbox.get(viewer.account()).forEach(state::receive);
            state.toasts.clear();
            return this;
        }

        void exchange(Actor sender) {
            var sent = List.copyOf(client.sent);
            client.sent.clear();
            port.inbox.clear();
            sent.forEach(bytes -> server.handle(sender.account(), ToServer.decode(bytes)));
            server.sync.flush();
            port.inbox.getOrDefault(sender.account(), List.of()).forEach(state::receive);
        }

        int land() {
            return server.realm.claims.count(server.realm.factionId(ada.persona()));
        }
    }

    private static BufferedImage render(World world, View view, int width, int height, int scale) {
        var ui = new Ui(world.state);
        BufferedImage image = null;
        for (int frame = 0; frame < (scale > 1 ? 12 : 3); frame++) {
            var canvas = new ImageCanvas(width, height, scale, world.client.textures);
            ui.frame(canvas, view, width, height, -50, -50);
            assertTrue(canvas.balanced());
            image = canvas.image;
        }
        return image;
    }

    private static void write(BufferedImage image, String name) {
        try {
            Files.createDirectories(OUT.resolve(name).getParent());
            ImageIO.write(image, "png", OUT.resolve(name + ".png").toFile());
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }

    @Test
    void paintsEveryScreen() {
        Map<String, Function<World, View>> views = new LinkedHashMap<>();
        for (MainView.Tab tab : MainView.Tab.values()) {
            views.put(tab.name().toLowerCase(), world -> new MainView(world.state, tab));
        }
        views.put("war_none", world -> new MainView(world.state, MainView.Tab.WAR));
        views.put("studio", world -> new FlagStudio(world.state, world.state.own().flag(), world.state.own().color(),
            world.state.own().name(), null, art -> {}));
        views.put("camp", world -> new CampView(world.state, new ToClient.Camp(new Site(FakePort.WORLD, 72, 64, 40),
            List.of(new ToClient.Target(new ChunkRef(FakePort.WORLD, 5, 2), world.server.realm.factionId(world.bea.persona()), "no_war")))));
        views.put("admin", world -> new AdminView(world.state));
        for (String page : List.of("FACTIONS", "LAND", "MESSAGES", "RULES")) {
            views.put("admin_" + page.toLowerCase(), world -> {
                UUID bea = world.server.realm.factionId(world.bea.persona());
                world.state.send(ToServer.Admin.of(ToServer.AdminAction.INSPECT, bea));
                world.exchange(world.port.actor(world.ada.account()));
                return new AdminView(world.state, page, bea);
            });
        }        views.entrySet().parallelStream().forEach(entry -> {
            String name = entry.getKey();
            var world = new World();
            if (name.startsWith("admin")) {
                world.rules.approval.accept("true");
                world.server.wars.declare(world.cy, world.server.realm.factionId(world.bea.persona()), "Unpaid tolls on the coast road");
                world.rules.approval.accept("false");
            }
            if (List.of("war", "admin", "overview").contains(name)) {
                world.besiege();
            }
            world.port.operator(world.port.actor(world.ada.account()));
            world.connect(world.ada);
            write(render(world, entry.getValue().apply(world), 537, 327, 2), name);
        });
        var world = new World();
        var guest = world.port.join("Marlowe", 0, 0);
        world.server.membership.invite(world.ada, "Marlowe");
        world.connect(guest);
        write(render(world, new SettleView(world.state, new Site(FakePort.WORLD, 200, 64, 200)), 537, 327, 2), "settle");
        write(render(world, new MainView(world.state, MainView.Tab.OVERVIEW), 537, 327, 2), "invites");
        assertTrue(ImageCanvas.hasFont());
        assertEquals(List.of(), List.copyOf(FakeClient.MISSING));
    }

    @Test
    void paintsTheDialogs() {
        var world = new World().besiege();
        world.port.operator(world.port.actor(world.ada.account()));
        world.connect(world.ada);
        UUID bea = world.server.realm.factionId(world.bea.persona());
        Map<String, Consumer<Ui>> dialogs = new LinkedHashMap<>();
        dialogs.put("dialog_faction", ui -> FactionSheet.open(ui, world.state, world.server.realm.factionId(world.cy.persona())));
        dialogs.put("dialog_declare", ui -> FactionSheet.declare(ui, world.state, bea));
        dialogs.put("dialog_message", ui -> Letters.compose(ui, world.state, bea, "Re: Border talks"));
        dialogs.put("dialog_choose", ui -> FactionSheet.choose(ui, world.state, "Declare War on", card -> true, id -> {}));
        dialogs.forEach((name, dialog) -> {
            var ui = new Ui(world.state);
            var view = new MainView(world.state, MainView.Tab.WAR);
            var canvas = new ImageCanvas(537, 327, 2, world.client.textures);
            ui.frame(canvas, view, 537, 327, -50, -50);
            dialog.accept(ui);
            canvas = new ImageCanvas(537, 327, 2, world.client.textures);
            ui.frame(canvas, view, 537, 327, -50, -50);
            assertTrue(canvas.balanced());
            write(canvas.image, name);
        });
        assertEquals(List.of(), List.copyOf(FakeClient.MISSING));
    }

    @Test
    void survivesSmallAndLargeWindows() {
        var world = new World().besiege();
        world.port.operator(world.port.actor(world.ada.account()));
        world.connect(world.ada);
        for (int[] size : new int[][] {{320, 240}, {427, 240}, {960, 540}}) {
            for (MainView.Tab tab : MainView.Tab.values()) {
                write(render(world, new MainView(world.state, tab), size[0], size[1], 1), "small/" + size[0] + "_" + tab.name().toLowerCase());
            }
            render(world, new FlagStudio(world.state, FlagArt.blank(), 0x336699, "", null, art -> {}), size[0], size[1], 1);
            render(world, new AdminView(world.state), size[0], size[1], 1);
        }
    }

    @Test
    void paintsTheHud() throws Exception {
        var world = new World().besiege();
        world.connect(world.ada);
        world.state.receive(new ToClient.Notice("siege_kill", ToClient.Tone.WAR, List.of("Ada", "Bea")));
        world.state.receive(new ToClient.Notice("land_claim", ToClient.Tone.GOOD, List.of("4")));
        for (int i = 0; i < 11; i++) {
            world.state.receive(new ToClient.Notice("camp_adjacent", ToClient.Tone.BAD, List.of()));
        }
        world.state.receive(new ToClient.Notice("mail_war_call", ToClient.Tone.WAR, List.of("Harbor Guild", "Red Dawn")));
        assertEquals(4, world.state.toasts.size());
        world.state.tick();
        Thread.sleep(300);
        var canvas = new ImageCanvas(537, 327, 2, world.client.textures);
        Hud.draw(canvas, world.state, 537, 327, false, 0);
        write(canvas.image, "hud");
        world.state.toasts.clear();
        world.state.receive(new ToClient.Rally(world.tamsin.account(), "Tamsin", new Site(FakePort.WORLD, 10, 68, 60), 60));
        world.state.receive(new ToClient.Rally(world.quill.account(), "Quill", new Site(FakePort.WORLD, 300, 64, -90), 60));
        world.port.actors.remove(world.bea.account());
        for (int i = 0; i < 62; i++) {
            world.port.ticks += 20;
            world.port.now += 1000;
            world.server.tick();
        }
        world.port.inbox.get(world.ada.account()).forEach(world.state::receive);
        world.state.toasts.clear();
        assertNotNull(world.state.ownSiege().awaited());
        canvas = new ImageCanvas(537, 327, 2, world.client.textures);
        Hud.draw(canvas, world.state, 537, 327, false, 0);
        write(canvas.image, "hud_rally_paused");
        assertTrue(world.state.glows(world.tamsin.account()));
        assertFalse(world.state.glows(world.bea.account()));
        assertEquals(me.danialisntcool.factionfriction.core.model.Tint.legible(0x2F6E4F), world.state.glowColor(world.tamsin.account()));
    }
    private static final class Hand {
        final World world;
        final Ui ui;
        final View view;

        Hand(World world, View view) {
            this.world = world;
            this.view = view;
            this.ui = new Ui(world.state);
            frame(-1, -1);
        }

        void frame(int x, int y) {
            ui.frame(new ImageCanvas(480, 270, 1, world.client.textures), view, 480, 270, x, y);
        }

        void drag(int button, int... path) {
            frame(path[0], path[1]);
            ui.press(button);
            for (int i = 0; i < path.length; i += 2) {
                frame(path[i], path[i + 1]);
            }
            ui.release(button);
            frame(path[path.length - 2], path[path.length - 1]);
            frame(path[path.length - 2], path[path.length - 1]);
        }

        void type(String text) {
            text.codePoints().forEach(ui::type);
            frame(-1, -1);
        }

        void key(int code, int modifiers) {
            ui.key(code, modifiers);
            frame(-1, -1);
        }

        void tabTo(String id) {
            for (int i = 0; i < 60 && !ui.focused(id); i++) {
                key(Keys.TAB, 0);
            }
            assertTrue(ui.focused(id), id);
        }
    }

    @Test
    void draggingOnTheMapClaimsAndReleasesLand() {
        var world = new World();
        world.connect(world.ada);
        var hand = new Hand(world, new MainView(world.state, MainView.Tab.LAND));
        int before = world.land();
        hand.drag(0, 304, 210, 330, 236);
        assertFalse(world.client.sent.isEmpty());
        world.exchange(world.ada);
        assertTrue(world.land() > before);
        hand.drag(1, 304, 210, 330, 236);
        world.exchange(world.ada);
        assertTrue(world.land() <= before);
    }

    @Test
    void foundingFromTheScreenWorksWithTheKeyboard() {
        var world = new World();
        var guest = world.port.join("Marlowe", 30, 0);
        world.connect(guest);
        var hand = new Hand(world, new SettleView(world.state, world.port.table(guest)));
        hand.tabTo("field:settle:name");
        hand.type("Marsh Lanterns");
        hand.tabTo("settle:create");
        hand.key(Keys.ENTER, 0);
        world.exchange(guest);
        assertEquals("ML", world.server.realm.named("Marsh Lanterns").tag);
        assertEquals("Marsh Lanterns", world.state.own().name());
    }

    @Test
    void warIsDeclaredWithATypedReason() {
        var world = new World();
        world.connect(world.ada);
        UUID bea = world.server.realm.factionId(world.bea.persona());
        var hand = new Hand(world, new MainView(world.state, MainView.Tab.WAR));
        FactionSheet.declare(hand.ui, world.state, bea);
        hand.frame(-1, -1);
        hand.tabTo("field:war:reason");
        hand.type("They took");
        hand.key(Keys.ENTER, 0);
        hand.type("our river");
        hand.tabTo("war:declare");
        hand.key(Keys.ENTER, 0);
        world.exchange(world.ada);
        assertEquals("They took our river", world.state.warWith(bea).reason());
        assertEquals(1, world.state.ownWars().size());
    }
    @Test
    void drawingInTheStudioChangesTheFlag() {
        var world = new World();
        world.connect(world.ada);
        int[][] saved = {null};
        var hand = new Hand(world, new FlagStudio(world.state, FlagArt.standard(0x336699), 0xAA2211, "", null, art -> saved[0] = art));
        hand.drag(0, 200, 120, 230, 150);
        hand.key(Keys.Z, Keys.CONTROL);
        hand.key('G', 0);
        hand.drag(0, 200, 120);
        hand.tabTo("studio:save");
        hand.key(Keys.ENTER, 0);
        assertNotNull(saved[0]);
        assertTrue(Arrays.stream(saved[0]).filter(pixel -> pixel == 0xFFAA2211).count() > 20);
    }
}
