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
import me.danialisntcool.factionfriction.core.ui.CampView;
import me.danialisntcool.factionfriction.core.ui.FakeClient;
import me.danialisntcool.factionfriction.core.ui.FlagStudio;
import me.danialisntcool.factionfriction.core.ui.Hud;
import me.danialisntcool.factionfriction.core.ui.ImageCanvas;
import me.danialisntcool.factionfriction.core.ui.Keys;
import me.danialisntcool.factionfriction.core.ui.MainView;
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
            Faction iron = server.membership.create(ada, "Ironwood Compact", "", 0x2F6E4F,
                FlagArt.encode(Layouts.NORDIC.paint(0x2F6E4F, 0xF1E6CC, 0xA33A2A)));
            server.membership.create(bea, "Red Dawn", "", 0xB5402F, FlagArt.encode(Layouts.RAYS.paint(0xB5402F, 0xF0C35A, 0)));
            server.membership.create(cy, "The Grey Tide Traders", "", 0x5B7C99,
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
            server.territory.tablePlaced(ada, new Site(FakePort.WORLD, 24, 64, 24));
            server.diplomacy.change(cy, iron.id, ToServer.PactAction.OFFER);
        }

        void claim(Actor actor, int x0, int z0, int x1, int z1) {
            var land = new ArrayList<Long>();
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    land.add(ChunkRef.pack(x, z));
                }
            }
            assertEquals(land.size(), server.territory.change(actor, ToServer.LandAction.CLAIM, FakePort.WORLD, land));
        }

        World besiege() {
            port.move(ada, 4, 2);
            var camp = new Site(FakePort.WORLD, 72, 64, 40);
            port.camps.add(camp);
            rules.prepSeconds.accept("0");
            server.conflict.campPlaced(port.actor(ada.account()), camp);
            var siege = server.realm.siegeAt(camp);
            siege.attackScore = 7;
            siege.defenseScore = 4;
            siege.campHealth = 3;
            port.ticks += 20 * 200;
            return this;
        }

        World connect(Actor viewer, Prefs.Look look) {
            client = new FakeClient(viewer.account());
            var prefs = new Prefs();
            prefs.look.accept(look.name());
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
            Files.createDirectories(OUT);
            ImageIO.write(image, "png", OUT.resolve(name + ".png").toFile());
        } catch (IOException failed) {
            throw new UncheckedIOException(failed);
        }
    }

    private static void sheet(String name, Function<Prefs.Look, BufferedImage> painter) {
        var images = Arrays.stream(Prefs.Look.values()).parallel().map(painter).toList();
        int w = images.get(0).getWidth();
        int h = images.get(0).getHeight();
        var sheet = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < images.size(); i++) {
            sheet.getGraphics().drawImage(images.get(i), i % 2 * w, i / 2 * h, null);
        }
        write(sheet, name);
    }

    @Test
    void paintsEveryScreenInEveryStyle() {
        Map<String, Function<World, View>> views = new LinkedHashMap<>();
        for (MainView.Tab tab : MainView.Tab.values()) {
            views.put(tab.name().toLowerCase(), world -> new MainView(world.state, tab));
        }
        views.put("studio", world -> new FlagStudio(world.state, world.state.own().flag(), world.state.own().color(),
            world.state.own().name(), null, art -> {}));
        views.put("camp", world -> new CampView(world.state, new ToClient.Camp(new Site(FakePort.WORLD, 72, 64, 40),
            List.of(new ToClient.Target(new ChunkRef(FakePort.WORLD, 5, 2), world.server.realm.factionId(world.bea.persona()), "")))));
        views.forEach((name, view) -> sheet(name, look -> {
            var world = new World();
            if (name.equals("war")) {
                world.besiege();
            }
            world.connect(world.ada, look);
            return render(world, view.apply(world), 480, 270, 2);
        }));
        sheet("found", look -> {
            var world = new World();
            var guest = world.port.join("Marlowe", 0, 0);
            world.server.membership.invite(world.ada, "Marlowe");
            world.connect(guest, look);
            return render(world, new MainView(world.state, MainView.Tab.OVERVIEW), 480, 270, 2);
        });
        assertTrue(ImageCanvas.hasFont());
        assertEquals(List.of(), List.copyOf(FakeClient.MISSING));
    }

    @Test
    void survivesSmallAndLargeWindows() {
        Arrays.stream(Prefs.Look.values()).parallel().forEach(look -> {
            var world = new World().besiege();
            world.connect(world.ada, look);
            for (int[] size : new int[][] {{320, 240}, {427, 240}, {960, 540}}) {
                for (MainView.Tab tab : MainView.Tab.values()) {
                    render(world, new MainView(world.state, tab), size[0], size[1], 1);
                }
                render(world, new FlagStudio(world.state, FlagArt.blank(), 0x336699, "", null, art -> {}), size[0], size[1], 1);
            }
        });
    }

    @Test
    void paintsTheHud() throws Exception {
        var world = new World().besiege();
        world.connect(world.ada, Prefs.Look.COMMAND);
        world.state.receive(new ToClient.Notice("siege_kill", ToClient.Tone.WAR, List.of("Ada", "Bea")));
        world.state.receive(new ToClient.Notice("land_claim", ToClient.Tone.GOOD, List.of("4")));
        world.state.tick();
        Thread.sleep(300);
        var canvas = new ImageCanvas(480, 270, 2, world.client.textures);
        Hud.draw(canvas, world.state, 480, 270, false);
        write(canvas.image, "hud");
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
        world.connect(world.ada, Prefs.Look.COMMAND);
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
        var guest = world.port.join("Marlowe", 0, 0);
        world.connect(guest, Prefs.Look.COMMAND);
        var hand = new Hand(world, new MainView(world.state, MainView.Tab.OVERVIEW));
        hand.tabTo("field:found:name");
        hand.type("Marsh Lanterns");
        hand.tabTo("found:create");
        hand.key(Keys.ENTER, 0);
        world.exchange(guest);
        assertEquals("ML", world.server.realm.named("Marsh Lanterns").tag);
        assertEquals("Marsh Lanterns", world.state.own().name());
    }

    @Test
    void drawingInTheStudioChangesTheFlag() {
        var world = new World();
        world.connect(world.ada, Prefs.Look.COMMAND);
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
