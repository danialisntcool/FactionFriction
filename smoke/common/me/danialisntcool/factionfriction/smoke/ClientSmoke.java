package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.client.FactionClient;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.flag.Layouts;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.core.ui.FlagStudio;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.mc.McClient;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ClientSmoke {
    private static int step;
    private static int wait = 60;

    private static void show(MainView.Tab tab, Prefs.Look look) {
        FactionClient.state().prefs.look.accept(look.name());
        FactionClient.open(tab);
    }

    private static ServerPlayer host() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void onServer(Runnable task) {
        Minecraft.getInstance().getSingleplayerServer().execute(() -> {
            try {
                task.run();
            } catch (Throwable broken) {
                FactionMod.LOGGER.error("SMOKE FAIL server task at step {}", step, broken);
                Smoke.failures.add("task" + step);
            }
        });
    }

    public static void clientTick() {
        var minecraft = Minecraft.getInstance();
        if (!Boolean.getBoolean("ff.smoke.client") || minecraft.player == null || minecraft.getSingleplayerServer() == null) {
            return;
        }
        if (--wait > 0) {
            return;
        }
        wait = 12;
        try {
            advance(step++);
        } catch (Throwable broken) {
            FactionMod.LOGGER.error("SMOKE FAIL client step {}", step - 1, broken);
            Smoke.failures.add("step" + (step - 1));
        }
    }

    private static void advance(int at) {
        var state = FactionClient.state();
        switch (at) {
            case 0 -> {
                onServer(() -> {
                    ServerPlayer player = host();
                    SmokeShim.command(player, "gamemode creative");
                    SmokeShim.command(player, "time set 1000");
                    SmokeShim.command(player, "weather clear");
                    SmokeShim.command(player, "effect give @s minecraft:night_vision infinite 1 true");
                    SmokeShim.command(player, "fill -14 98 -14 30 98 30 minecraft:grass_block");
                    SmokeShim.command(player, "fill -14 99 -14 30 110 30 minecraft:air");
                    SmokeShim.command(player, "tp @s 8.5 99 14.5 180 8");
                });
                wait = 60;
            }
            case 1 -> {
                Smoke.check("client.connected", state.connected());
                Hooks.client();
                if (state.own() == null) {
                    show(MainView.Tab.OVERVIEW, Prefs.Look.WAR_TABLE);
                }
            }
            case 2 -> SmokeShim.shot("01_found");
            case 3 -> {
                state.send(new ToServer.Create("Ironwood Compact", "", 0x2F6E4F, FlagArt.encode(Layouts.NORDIC.paint(0x2F6E4F, 0xF1E6CC, 0xA33A2A))));
                wait = 20;
            }
            case 4 -> {
                Smoke.check("client.founded", state.own() != null);
                var land = new ArrayList<Long>();
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        land.add(ChunkRef.pack(x, z));
                    }
                }
                state.send(new ToServer.Land(ToServer.LandAction.CLAIM, state.port.world(), land));
                state.send(new ToServer.Land(ToServer.LandAction.FORCE, state.port.world(), List.of(ChunkRef.pack(0, 0))));
                wait = 20;
            }
            case 5 -> {
                Smoke.check("client.claims", state.land.owner(state.port.world(), 0, 0) != null && state.land.forced(state.port.world(), 0, 0));
                show(MainView.Tab.OVERVIEW, Prefs.Look.WAR_TABLE);
            }
            case 6 -> {
                SmokeShim.shot("02_overview_war_table");
                show(MainView.Tab.LAND, Prefs.Look.COMMAND);
                wait = 40;
            }
            case 7 -> {
                SmokeShim.shot("03_land_command");
                show(MainView.Tab.RANKS, Prefs.Look.LEDGER);
            }
            case 8 -> {
                SmokeShim.shot("04_ranks_ledger");
                show(MainView.Tab.MEMBERS, Prefs.Look.CLASSIC);
            }
            case 9 -> {
                SmokeShim.shot("05_members_classic");
                state.port.show(new FlagStudio(state, state.own().flag(), state.own().color(), state.own().name(), null, art -> {}));
            }
            case 10 -> {
                SmokeShim.shot("06_studio");
                McClient.closeScreen();
                onServer(() -> {
                    ServerPlayer player = host();
                    SmokeShim.place(player, ModContent.flag(), new BlockPos(5, 99, 8));
                    SmokeShim.place(player, ModContent.table(), new BlockPos(8, 99, 9));
                    SmokeShim.place(player, ModContent.flag(), new BlockPos(11, 99, 6));
                    player.level().setBlock(new BlockPos(11, 99, 9), ModContent.camp().defaultBlockState(), Block.UPDATE_ALL);
                });
                wait = 40;
            }
            case 11 -> {
                Smoke.check("table.set", state.own().table() != null);
                SmokeShim.shot("07_blocks");
                onServer(() -> SmokeShim.command(host(), "tp @s 8.5 99 11.2 180 38"));
                wait = 20;
            }
            case 12 -> {
                SmokeShim.shot("08_table");
                onServer(() -> {
                    ServerPlayer player = host();
                    SmokeShim.command(player, "tp @s 8.5 99 14.5 180 8");
                    FactionMod.server().rules.prepSeconds.accept("0");
                    FactionMod.server().rules.onlinePercent.accept("0");
                    FactionMod.server().rules.newShield.accept("0");
                    var core = FactionMod.server();
                    core.realm.factionOf(player.getUUID()).shieldUntil = 0;
                    String world = state.port.world();
                    var foe = new Actor(new UUID(9, 9), new UUID(9, 9), "Marlowe", false, false, false, new ChunkRef(world, 2, 0));
                    var red = core.membership.create(foe, "Red Dawn", "", 0xB5402F, FlagArt.encode(Layouts.RAYS.paint(0xB5402F, 0xF0C35A, 0)));
                    core.territory.change(foe, ToServer.LandAction.CLAIM, world, List.of(ChunkRef.pack(2, 0), ChunkRef.pack(3, 0)));
                    var site = new Site(world, 24, 99, 8);
                    player.level().setBlock(new BlockPos(24, 99, 8), ModContent.camp().defaultBlockState(), Block.UPDATE_ALL);
                    core.conflict.campPlaced(FactionMod.bridge().describe(player), site);
                    Smoke.check("siege.started", core.realm.siegeAt(site) != null);
                    Smoke.check("block.guard", red != null && Guard.stopsBuilding(player, player.level(), new BlockPos(60, 99, 8)));
                });
                wait = 40;
            }
            case 13 -> {
                Smoke.check("client.siege", state.ownSiege() != null);
                SmokeShim.shot("09_siege_hud");
                McClient.chat(host().getDisplayName().copy().append(": testing chat colors"));
                onServer(() -> {
                    SmokeShim.command(host(), "scoreboard objectives add smoke dummy");
                    SmokeShim.command(host(), "scoreboard objectives setdisplay list smoke");
                });
                var ally = new UUID(7, 7);
                var foe = new UUID(8, 8);
                var red = state.cards().stream().filter(card -> card.name().equals("Red Dawn")).findFirst().orElseThrow();
                state.receive(new me.danialisntcool.factionfriction.core.net.ToClient.Identities(false, List.of(
                    new me.danialisntcool.factionfriction.core.net.ToClient.Identity(ally, state.own().id(), "Military", 0xC8553D),
                    new me.danialisntcool.factionfriction.core.net.ToClient.Identity(foe, red.id(), "Founder", 0xF2C14E))));
                SmokeShim.stranger(ally, "Tamsin", 7.2, 99, 10.5);
                SmokeShim.stranger(foe, "Marlowe", 9.8, 99, 10.5);
                Smoke.check("glow.teammate", state.glows(ally) && !state.glows(foe));
                SmokeShim.tabList(true);
                wait = 25;
            }
            case 14 -> {
                SmokeShim.shot("10_chat_tab");
                SmokeShim.tabList(false);
                show(MainView.Tab.WAR, Prefs.Look.WAR_TABLE);
            }
            case 15 -> {
                SmokeShim.shot("11_war");
                McClient.closeScreen();
                SmokeShim.thirdPerson();
            }
            case 16 -> {
                SmokeShim.shot("12_third_person");
                onServer(() -> {
                    var core = FactionMod.server();
                    Smoke.check("name.decorated", host().getDisplayName().getString().contains("[IC]"));
                    core.conflict.cancelAll(core.realm.factionOf(host().getUUID()));
                });
            }
            case 17 -> wait = MapScreens.open("xaeroworldmap") ? 80 : 1;
            case 18, 21 -> MapScreens.rightClick();
            case 19 -> SmokeShim.shot("13_map_xaero");
            case 20 -> {
                McClient.closeScreen();
                wait = MapScreens.open("journeymap") ? 80 : 1;
            }
            case 22 -> SmokeShim.shot("14_map_journeymap");
            case 23 -> {
                McClient.closeScreen();
                if (Profiles.available()) {
                    Smoke.check("switchy.first.founder", state.own() != null);
                    onServer(() -> Profiles.change(host(), true));
                    wait = 80;
                }
            }
            case 24 -> {
                if (Profiles.available()) {
                    Smoke.check("switchy.second.empty", state.connected() && state.own() == null);
                    onServer(() -> {
                        Smoke.check("switchy.persona.separate", !Compat.persona(host()).equals(host().getUUID()));
                        Profiles.change(host(), false);
                    });
                    wait = 80;
                }
            }
            case 25 -> {
                if (Profiles.available()) {
                    Smoke.check("switchy.first.kept", state.own() != null && state.own().name().equals("Ironwood Compact"));
                }
                FactionMod.LOGGER.info("SMOKE DONE failures={}", Smoke.failures);
                Minecraft.getInstance().stop();
            }
            default -> {
            }
        }
    }

    private ClientSmoke() {}
}

