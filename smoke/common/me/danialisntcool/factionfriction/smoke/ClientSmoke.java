package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.client.Borders;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.flag.Layouts;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import me.danialisntcool.factionfriction.core.ui.FlagStudio;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.mc.McClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class ClientSmoke {
    private static final int FLOOR = 98;
    private static final BlockPos TABLE = new BlockPos(8, FLOOR + 1, 9);
    private static final BlockPos CAMP = new BlockPos(24, FLOOR + 1, 8);
    private static final BlockPos FOE_TABLE = new BlockPos(40, FLOOR + 1, 8);
    private static final BlockPos GREY_TABLE = new BlockPos(-40, FLOOR + 1, 40);
    private static final BlockPos FOE_GLASS = new BlockPos(38, FLOOR + 2, 4);
    private static final BlockPos OWN_GLASS = new BlockPos(20, FLOOR + 2, 4);

    private record Step(int pause, Runnable action) {}

    private static final List<Step> steps = new ArrayList<>();
    private static int step;
    private static int wait = 60;
    private static int shots;

    private static void then(int wait, Runnable action) {
        steps.add(new Step(wait, action));
    }

    private static ServerPlayer host() {
        return Minecraft.getInstance().getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private static FactionServer core() {
        return FactionMod.server();
    }

    private static ClientState state() {
        return FactionClient.state();
    }

    private static void server(int wait, Runnable task) {
        then(wait, () -> {
            int at = step;
            Minecraft.getInstance().getSingleplayerServer().execute(() -> {
                try {
                    task.run();
                } catch (Throwable broken) {
                    FactionMod.LOGGER.error("SMOKE FAIL server task at step {}", at, broken);
                    Smoke.failures.add("task" + at);
                }
            });
        });
    }

    private static void shot(String name) {
        SmokeShim.shot(String.format(Locale.ROOT, "%02d_%s", ++shots, name));
    }

    private static void command(String command) {
        SmokeShim.command(host(), command);
    }

    private static void look(int wait, String place) {
        server(wait, () -> command("tp @s " + place));
    }

    private static void use(ServerPlayer player, ItemStack stack, BlockPos on) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.level(), stack, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static Site site(BlockPos pos) {
        return new Site(state().port.world(), pos.getX(), pos.getY(), pos.getZ());
    }

    private static Actor stranger(int seed, String name, BlockPos pos) {
        return new Actor(new UUID(seed, seed), new UUID(seed, seed), name, false, false, false, site(pos).chunk());
    }

    private static Faction found(Actor actor, BlockPos table, String name, int color, byte[] art) {
        host().level().setBlock(table, ModContent.table().defaultBlockState(), Block.UPDATE_ALL);
        Faction faction = core().membership.create(actor, site(table), name, "", color, art);
        faction.shieldUntil = 0;
        return faction;
    }

    private static void menu(MainView.Tab tab, int wait) {
        then(wait, () -> FactionClient.open(tab));
        then(2, () -> shot("menu_" + tab.name().toLowerCase(Locale.ROOT)));
    }

    public static void clientTick() {
        var minecraft = Minecraft.getInstance();
        if (!Boolean.getBoolean("ff.smoke.client") || minecraft.player == null || minecraft.getSingleplayerServer() == null || step < 0 || --wait > 0) {
            return;
        }
        if (steps.isEmpty()) {
            plan();
        }
        if (step >= steps.size()) {
            FactionMod.LOGGER.info("SMOKE DONE failures={}", Smoke.failures);
            step = Integer.MIN_VALUE;
            minecraft.stop();
            return;
        }
        Step now = steps.get(step++);
        wait = now.pause;
        try {
            now.action.run();
        } catch (Throwable broken) {
            FactionMod.LOGGER.error("SMOKE FAIL client step {}", step - 1, broken);
            Smoke.failures.add("step" + (step - 1));
        }
    }

    private static void plan() {
        if (Boolean.getBoolean("ff.smoke.terrain")) {
            terrain();
            return;
        }
        founding();
        neighbours();
        protection();
        scenery();
        war();
        moving();
        talking();
        people();
        maps();
        profiles();
    }

    private static int ground(int x, int z) {
        var level = host().level();
        var pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        while (level.getBlockState(pos.below()).is(BlockTags.LOGS)) {
            pos.move(0, -1, 0);
        }
        return pos.getY();
    }

    private static void stand(int x, int z, int above, int yaw, int pitch) {
        server(50, () -> command("tp @s " + x + ".5 " + (ground(x, z) + above) + " " + z + ".5 " + yaw + " " + pitch));
        server(1, () -> {
            var places = Borders.places();
            long right = places.stream().filter(place -> place.getY() == ground(place.getX(), place.getZ())).count();
            long buried = places.stream().filter(place -> place.getY() < ground(place.getX(), place.getZ())).count();
            FactionMod.LOGGER.info("SMOKE borders {} pieces, {} on the ground, {} buried", places.size(), right, buried);
            Smoke.check("borders.terrain", !places.isEmpty() && buried == 0 && right * 10 >= places.size() * 9);
        });
        then(2, () -> shot("terrain"));
    }

    private static void terrain() {
        server(60, () -> {
            command("gamemode creative");
            command("time set 1000");
            command("weather clear");
            command("tp @s 8.5 " + (ground(8, 12) + 1) + " 12.5 180 20");
        });
        server(8, () -> {
            var floor = new BlockPos(8, ground(8, 8) - 1, 8);
            use(host(), new ItemStack(ModContent.table()), floor);
            var table = new Site(state().port.world(), 8, floor.getY() + 1, 8);
            Smoke.check("terrain.founded", core().membership.create(FactionMod.bridge().describe(host()), table, "Ironwood Compact", "",
                0x2F6E4F, FlagArt.encode(Layouts.NORDIC.paint(0x2F6E4F, 0xF1E6CC, 0xA33A2A))) != null);
            var land = new ArrayList<Long>();
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    land.add(ChunkRef.pack(x, z));
                }
            }
            core().territory.change(FactionMod.bridge().describe(host()), ToServer.LandAction.CLAIM, state().port.world(), land);
        });
        stand(24, 24, 1, -45, 12);
        stand(-8, -8, 1, 135, 12);
        stand(28, 0, 1, -90, 15);
        stand(40, 14, 1, 100, 12);
        server(10, () -> command("time set 18000"));
        stand(24, 24, 2, 45, 12);
        then(6, () -> FactionClient.open(MainView.Tab.OVERVIEW));
        then(2, () -> shot("menu"));
    }

    private static void founding() {        server(50, () -> {
            command("gamemode creative");
            command("time set 1000");
            command("weather clear");
            command("effect give @s minecraft:night_vision infinite 1 true");
            for (int y = 99; y < 116; y += 6) {
                command("fill -20 " + y + " -20 60 " + (y + 5) + " 44 minecraft:air");
            }
            command("fill -20 98 -20 60 98 44 minecraft:grass_block");
            command("tp @s 8.5 99 14.5 180 8");
            core().rules.prepSeconds.accept("0");
            core().rules.onlinePercent.accept("0");
            core().rules.newShield.accept("0");
            core().rules.letterPause.accept("0");
            SmokeShim.allowCommands(host());
        });
        then(4, () -> {
            Smoke.check("client.connected", state().connected());
            Hooks.client();
            Smoke.check("key.default", FactionClient.keys()[0].saveString().equals("key.keyboard.g"));
            FactionClient.open(MainView.Tab.OVERVIEW);
            Smoke.check("key.before.founding", McClient.screen() == null && !state().toasts.isEmpty());
        });
        then(2, () -> shot("before_founding"));
        server(8, () -> {
            use(host(), new ItemStack(ModContent.table()), TABLE.below());
            Smoke.check("table.placed", host().level().getBlockState(TABLE).is(ModContent.table()));
            use(host(), ItemStack.EMPTY, TABLE);
        });
        then(8, () -> {
            Smoke.check("table.opens.founding", McClient.screen() != null);
            shot("found_at_table");
            state().send(new ToServer.Create(site(TABLE), "Ironwood Compact", "", 0x2F6E4F,
                FlagArt.encode(Layouts.NORDIC.paint(0x2F6E4F, 0xF1E6CC, 0xA33A2A))));
        });
        then(8, () -> {
            Smoke.check("client.founded", state().own() != null && site(TABLE).equals(state().own().table()));
            Smoke.check("table.claims.chunk", state().land.owner(state().port.world(), 0, 0) != null);
            McClient.closeScreen();
            var land = new ArrayList<Long>();
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    land.add(ChunkRef.pack(x, z));
                }
            }
            state().send(new ToServer.Land(ToServer.LandAction.CLAIM, state().port.world(), land));
            state().send(new ToServer.Land(ToServer.LandAction.FORCE, state().port.world(), List.of(ChunkRef.pack(1, 1))));
        });
        then(8, () -> {
            Smoke.check("client.claims", state().land.owner(state().port.world(), -1, -1) != null && state().land.forced(state().port.world(), 1, 1));
            FactionClient.open(MainView.Tab.OVERVIEW);
            Smoke.check("key.after.founding", McClient.screen() != null);
            McClient.closeScreen();
        });
    }

    private static void neighbours() {
        server(10, () -> {
            var foe = stranger(9, "Marlowe", FOE_TABLE);
            var grey = stranger(8, "Tamsin", GREY_TABLE);
            Faction own = core().realm.factionOf(host().getUUID());
            own.shieldUntil = 0;
            Faction red = found(foe, FOE_TABLE, "Red Dawn", 0xB5402F, FlagArt.encode(Layouts.RAYS.paint(0xB5402F, 0xF0C35A, 0)));
            Faction tide = found(grey, GREY_TABLE, "Grey Tide", 0x6E8298, FlagArt.encode(Layouts.NORDIC.paint(0x6E8298, 0xE8E4D8, 0x34465C)));
            core().territory.change(foe, ToServer.LandAction.CLAIM, state().port.world(), List.of(ChunkRef.pack(3, 0), ChunkRef.pack(3, 1)));
            Smoke.check("alliance.offer", core().alliances.change(grey, own.id, ToServer.AllyAction.OFFER));
            Smoke.check("letter.sent", core().mail.write(foe, own.id, "The river crossing", "Keep your builders off our bridge."));
            Smoke.check("neighbours", red != null && tide != null);
        });
        then(3, () -> {
            Smoke.check("inbox.unread", state().unread() >= 2);
            var offer = state().letters().stream().filter(letter -> letter.kind() == Letter.Kind.ALLIANCE).findFirst();
            Smoke.check("inbox.alliance", offer.isPresent());
            offer.ifPresent(letter -> state().send(new ToServer.AnswerLetter(letter.id(), true)));
        });
        menu(MainView.Tab.INBOX, 6);
        then(1, () -> Smoke.check("alliance.accepted", state().cards().stream().anyMatch(card -> card.name().equals("Grey Tide")
            && state().stance(card.id()) == ToClient.Stance.ALLIED)));
        menu(MainView.Tab.OVERVIEW, 4);
        menu(MainView.Tab.MEMBERS, 4);
        menu(MainView.Tab.RANKS, 4);
        menu(MainView.Tab.LAND, 30);
        menu(MainView.Tab.ALLIANCES, 4);
        menu(MainView.Tab.WAR, 4);
        menu(MainView.Tab.SETTINGS, 4);
        then(6, () -> state().port.show(new FlagStudio(state(), state().own().flag(), state().own().color(), state().own().name(), null, art -> {})));
        then(2, () -> shot("studio"));
        then(2, McClient::closeScreen);
    }

    private static void protection() {
        server(16, () -> {
            ServerPlayer player = host();
            var level = player.level();
            var ground = new BlockPos(44, FLOOR, 10);
            Smoke.check("guard.break", !player.gameMode.destroyBlock(ground) && level.getBlockState(ground).is(Blocks.GRASS_BLOCK));
            Smoke.check("guard.table", !player.gameMode.destroyBlock(FOE_TABLE) && level.getBlockState(FOE_TABLE).is(ModContent.table()));
            use(player, new ItemStack(Blocks.STONE), ground);
            Smoke.check("guard.place", level.getBlockState(ground.above()).isAir());
            Smoke.check("guard.event.use", !Ask.mayUse(player, ground));
            Smoke.check("guard.event.break", !Ask.mayBreak(player, ground) && Ask.mayBreak(player, new BlockPos(2, FLOOR, 2)));
            var stand = new ArmorStand(level, 44.5, FLOOR + 1, 6.5);
            var mine = new ArmorStand(level, 2.5, FLOOR + 1, 2.5);
            level.addFreshEntity(stand);
            level.addFreshEntity(mine);
            player.attack(stand);
            player.attack(mine);
            Smoke.check("guard.attack", stand.isAlive() && !mine.isAlive());
            stand.discard();
            mine.discard();
            level.setBlock(FOE_GLASS, Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(OWN_GLASS, Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
            level.addFreshEntity(new PrimedTnt(level, 30.5, FLOOR + 1, 12.5, player) {
                @Override
                public void tick() {
                    level().setBlock(new BlockPos(45, FLOOR, 11), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level().destroyBlock(new BlockPos(46, FLOOR, 11), false);
                    level().setBlock(new BlockPos(3, FLOOR, 2), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    discard();
                }
            });
            Ask.packet(player, () -> {
                Smoke.check("guard.spawn.stand", !level.addFreshEntity(new ArmorStand(level, 44.5, FLOOR + 1, 4.5))
                    && level.addFreshEntity(new ArmorStand(level, 1.5, FLOOR + 1, 1.5)));
                Smoke.check("guard.spawn.experience", level.addFreshEntity(new ExperienceOrb(level, 44.5, FLOOR + 1, 5.5, 1)));
                level.setBlock(new BlockPos(47, FLOOR, 11), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(new BlockPos(4, FLOOR, 2), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            });
            if (Gunfire.available()) {
                command("tp @s 29.5 99 4.5 -90 0");
                Gunfire.draw(player);
            }
        });
        server(2, () -> {
            var level = host().level();
            Smoke.check("guard.mod.setblock", level.getBlockState(new BlockPos(45, FLOOR, 11)).is(Blocks.GRASS_BLOCK));
            Smoke.check("guard.mod.destroy", level.getBlockState(new BlockPos(46, FLOOR, 11)).is(Blocks.GRASS_BLOCK));
            Smoke.check("guard.mod.packet", level.getBlockState(new BlockPos(47, FLOOR, 11)).is(Blocks.GRASS_BLOCK)
                && level.getBlockState(new BlockPos(4, FLOOR, 2)).is(Blocks.STONE));
            Smoke.check("guard.mod.own.land", level.getBlockState(new BlockPos(3, FLOOR, 2)).is(Blocks.STONE));
        });
        then(1, () -> wait = Gunfire.available() ? 40 : 1);
        for (int side = -90; side <= 90; side += 180) {
            float yaw = side;
            server(1, () -> {
                if (Gunfire.available()) {
                    FactionMod.LOGGER.info("SMOKE shot {} at {}", Gunfire.fire(host(), 0, yaw), yaw);
                }
            });
            then(1, () -> {
                if (Gunfire.available()) {
                    wait = 20;
                    shot("gun");
                }
            });
        }
        server(4, () -> {
            var level = host().level();
            if (Gunfire.available()) {
                Smoke.check("tacz.foreign.glass", level.getBlockState(FOE_GLASS).is(Blocks.GLASS));
                boolean breaks = Gunfire.breaks(Blocks.GLASS.defaultBlockState());
                FactionMod.LOGGER.info("SMOKE shot breaks glass: {}", breaks);
                Smoke.check("tacz.own.glass", level.getBlockState(OWN_GLASS).isAir() == breaks);
                host().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            level.removeBlock(FOE_GLASS, false);
            level.removeBlock(OWN_GLASS, false);
        });
    }

    private static void scenery() {
        server(16, () -> {
            ServerPlayer player = host();
            use(player, new ItemStack(ModContent.flag()), new BlockPos(5, FLOOR, 8));
            use(player, new ItemStack(ModContent.flag()), new BlockPos(11, FLOOR, 6));
            player.level().setBlock(new BlockPos(11, FLOOR + 1, 9), ModContent.camp().defaultBlockState(), Block.UPDATE_ALL);
            command("tp @s 8.5 99 14.5 180 8");
        });
        then(2, () -> shot("blocks"));
        look(12, "8.5 99 11.6 180 32");
        then(2, () -> shot("table"));
        look(12, "11.5 99 11.8 180 32");
        then(2, () -> shot("camp"));
        String[] angles = {"5.5 99 9.6 180 -62", "4.4 99 9.4 200 -50", "6.6 101 9.6 150 -38", "5.5 99 6.6 0 -62"};
        for (String angle : angles) {
            look(10, angle);
            then(2, () -> shot("flag_angle"));
        }
        look(14, "24.5 99 24.5 -45 14");
        then(2, () -> {
            Smoke.check("borders.built", Borders.visible());
            shot("borders_full");
            state().prefs.borderHeight.accept(Prefs.BorderHeight.HALF_BLOCK.name());
        });
        then(2, () -> {
            shot("borders_half");
            state().prefs.borderHeight.reset();
        });
        server(20, () -> {
            command("time set 18000");
            command("effect clear @s");
            command("tp @s 28.5 99 12.5 -120 10");
        });
        then(2, () -> shot("borders_night"));
        server(10, () -> {
            command("time set 1000");
            command("effect give @s minecraft:night_vision infinite 1 true");
        });
    }

    private static void war() {
        then(10, () -> state().send(new ToServer.DeclareWar(state().cards().stream().filter(card -> card.name().equals("Red Dawn")).findFirst()
            .orElseThrow().id(), "They burned our bridge")));
        server(8, () -> {
            command("tp @s 24.5 99 13.5 180 14");
            use(host(), new ItemStack(ModContent.camp()), CAMP.below());
            Smoke.check("camp.placed", host().level().getBlockState(CAMP).is(ModContent.camp()));
            use(host(), ItemStack.EMPTY, CAMP);
        });
        then(8, () -> {
            Smoke.check("war.declared", state().ownWars().size() == 1);
            Smoke.check("camp.opens", McClient.screen() != null);
            shot("camp_menu");
        });
        then(26, McClient::closeScreen);
        then(1, () -> {
            Smoke.check("siege.started", state().ownSiege() != null);
            shot("siege_hud");
        });
        menu(MainView.Tab.WAR, 6);
        then(2, McClient::closeScreen);
        server(140, () -> core().rules.logoutSeconds.accept("5"));
        then(2, () -> {
            Smoke.check("siege.paused", state().ownSiege() != null && state().ownSiege().awaited() != null);
            shot("siege_paused");
        });
        server(44, () -> {
            Smoke.check("siege.paused.table", !host().gameMode.destroyBlock(FOE_TABLE));
            core().rules.returnMinutes.accept("0");
        });
        server(10, () -> {
            command("tp @s 40.5 99 12.5 180 20");
            Smoke.check("siege.resumed", core().realm.sieges.values().stream().noneMatch(siege -> siege.paused()));
            for (int hit = 1; hit < core().rules.tableStrength.get(); hit++) {
                Smoke.check("war.table.hit" + hit, !host().gameMode.destroyBlock(FOE_TABLE) && host().level().getBlockState(FOE_TABLE).is(ModContent.table()));
            }
            Smoke.check("war.table.breaks", host().gameMode.destroyBlock(FOE_TABLE) && host().level().getBlockState(FOE_TABLE).isAir());
            Smoke.check("war.won", core().realm.named("Red Dawn") == null && core().realm.factionOf(host().getUUID()).wins == 1
                && core().realm.wars.isEmpty());
            host().level().removeBlock(CAMP, false);
        });
        then(2, () -> shot("war_won"));
        server(10, () -> command("ff admin panel"));
        then(4, () -> {
            Smoke.check("admin.panel", McClient.screen() != null && state().operator());
            shot("admin_panel");
            McClient.closeScreen();
        });
    }

    private static void moving() {
        var turned = new net.minecraft.world.level.block.state.BlockState[1];
        server(4, () -> {
            command("tp @s 8.5 99 14.5 180 8");
            core().rules.reach.accept("0");
            turned[0] = host().level().getBlockState(TABLE);
            Smoke.check("table.lifted", host().gameMode.destroyBlock(TABLE) && core().realm.factionOf(host().getUUID()).table == null);
        });
        then(2, () -> shot("table_lifted"));
        server(30, () -> core().realm.factionOf(host().getUUID()).tableBy = 0);
        server(2, () -> {
            Smoke.check("table.returned", host().level().getBlockState(TABLE) == turned[0]
                && site(TABLE).equals(core().realm.factionOf(host().getUUID()).table));
            Smoke.check("table.lifted.again", host().gameMode.destroyBlock(TABLE));
            use(host(), new ItemStack(ModContent.table()), TABLE.west(4).below());
        });
        server(4, () -> Smoke.check("table.moved", site(TABLE.west(4)).equals(core().realm.factionOf(host().getUUID()).table)));
    }

    private static void talking() {
        Smoke.check("key.rally", FactionClient.keys()[3].saveString().equals("key.keyboard.period"));
        server(10, () -> command("fc"));
        then(10, () -> {
            Smoke.check("chat.tuned", core().comms.tuned(host().getUUID()));
            Minecraft.getInstance().getConnection().sendChat("secret plan");
        });
        server(6, () -> command("fc sent with a command"));
        server(6, () -> command("ff chat"));
        then(12, () -> Minecraft.getInstance().getConnection().sendChat("public words"));
        then(2, () -> shot("faction_chat"));
        look(20, "8.5 99 14.5 200 4");
        then(10, () -> {
            state().receive(new ToClient.Rally(new UUID(7, 7), "Wren", site(new BlockPos(24, FLOOR + 1, -14)), 60));
            state().receive(new ToClient.Rally(new UUID(8, 8), "Tamsin", site(new BlockPos(-60, FLOOR + 1, 60)), 60));
            state().receive(new ToClient.Notice("rally", ToClient.Tone.WAR, List.of("Wren", "24", "-14")));
        });
        then(2, () -> {
            Smoke.check("rally.markers", state().rallies().size() == 2);
            shot("rally");
        });
        then(1, () -> state().prefs.rallies.accept("false"));
    }

    private static void people() {
        server(12, () -> {
            Smoke.check("name.decorated", host().getDisplayName().getString().contains("[IC]"));
            command("tp @s 8.5 99 14.5 180 8");
            command("scoreboard objectives add smoke dummy");
            command("scoreboard objectives setdisplay list smoke");
        });
        then(12, () -> {
            McClient.chat(host().getDisplayName().copy().append(": testing chat colors"));
            var friend = new UUID(7, 7);
            var other = new UUID(8, 8);
            var grey = state().cards().stream().filter(card -> card.name().equals("Grey Tide")).findFirst().orElseThrow();
            state().receive(new ToClient.Identities(false, List.of(new ToClient.Identity(friend, state().own().id(), "Military", 0xC8553D),
                new ToClient.Identity(other, grey.id(), "Founder", 0xF2C14E))));
            SmokeShim.stranger(friend, "Wren", 7.2, 99, 10.9);
            SmokeShim.stranger(other, "Tamsin", 9.8, 99, 10.9);
            SmokeShim.tabList(true);
        });
        then(4, () -> {
            shot("names_tab_list");
            SmokeShim.tabList(false);
        });
    }

    private static void maps() {
        var land = List.of(ChunkRef.pack(-1, -1), ChunkRef.pack(0, -1), ChunkRef.pack(-1, 0));
        for (String mod : List.of("xaeroworldmap", "journeymap", "voxelmap")) {
            then(1, () -> wait = MapScreens.open(mod) ? 60 : 1);
            for (boolean claim : new boolean[] {false, true}) {
                then(1, () -> {
                    if (MapScreens.shown(mod)) {
                        shot(mod + (claim ? "_unclaimed" : "_before"));
                        state().send(new ToServer.Land(claim ? ToServer.LandAction.CLAIM : ToServer.LandAction.UNCLAIM, state().port.world(), land));
                        wait = 10;
                    }
                });
                then(1, () -> {
                    if (MapScreens.shown(mod)) {
                        shot(mod + "_half_second");
                        Smoke.check("map.current." + mod + (claim ? ".claimed" : ".unclaimed"), MapScreens.current(mod, claim));
                        wait = 20;
                    }
                });
            }
            then(1, () -> {
                if (MapScreens.shown(mod)) {
                    shot(mod + "_claimed_again");
                    MapScreens.rightClick();
                    wait = 6;
                }
            });
            then(3, () -> {
                if (MapScreens.shown(mod)) {
                    shot(mod + "_menu");
                }
                McClient.closeScreen();
            });
        }
        then(10, () -> state().send(new ToServer.Land(ToServer.LandAction.UNCLAIM, state().port.world(), land)));
        then(10, () -> {
            shot("minimap_unclaimed");
            state().send(new ToServer.Land(ToServer.LandAction.CLAIM, state().port.world(), land));
        });
        then(2, () -> shot("minimap_claimed"));
    }

    private static void profiles() {
        then(1, () -> {
            if (Profiles.available()) {
                Smoke.check("switchy.first.founder", state().own() != null);
                wait = 80;
                Minecraft.getInstance().getSingleplayerServer().execute(() -> Profiles.change(host(), true));
            }
        });
        then(1, () -> {
            if (Profiles.available()) {
                Smoke.check("switchy.second.empty", state().connected() && state().own() == null);
                wait = 80;
                Minecraft.getInstance().getSingleplayerServer().execute(() -> {
                    Smoke.check("switchy.persona.separate", !Compat.persona(host()).equals(host().getUUID()));
                    Profiles.change(host(), false);
                });
            }
        });
        then(4, () -> {
            if (Profiles.available()) {
                Smoke.check("switchy.first.kept", state().own() != null && state().own().name().equals("Ironwood Compact"));
            }
        });
    }

    private ClientSmoke() {}
}
