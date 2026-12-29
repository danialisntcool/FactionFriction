package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.UUID;

public final class ServerSmoke {
    private static final int START = 60;
    private static final int FINISH = 180;
    private static final int PATIENCE = 2400;

    private static final BlockPos TABLE = new BlockPos(5, 100, 12);

    private static int serverTicks;
    private static Trial trial;

    public static void serverTick(MinecraftServer server) {
        if (!Boolean.getBoolean("ff.smoke.server")) {
            return;
        }
        serverTicks++;
        boolean finished = serverTicks >= FINISH && (trial == null || serverTicks >= PATIENCE || Atlas.ready(trial));
        try {
            if (serverTicks == START) {
                trial = serverChecks(server);
                Companions.launch(trial);
            } else if (finished && trial != null) {
                Atlas.check(trial);
                Smoke.check("table.returned", server.overworld().getBlockState(TABLE).is(ModContent.table())
                    && FactionMod.server().realm.factions.get(trial.faction()).table != null);
                Companions.settle(trial);
                FactionMod.server().membership.dissolve(FactionMod.server().realm.factions.get(trial.faction()), "disbanded");
                FactionMod.save();
            }
        } catch (Throwable broken) {
            FactionMod.LOGGER.error("SMOKE FAIL server checks", broken);
            Smoke.failures.add("exception");
        }
        if (finished) {
            FactionMod.LOGGER.info("SMOKE DONE failures={}", Smoke.failures);
            server.halt(false);
        }
    }

    private static Actor stranger(ChunkRef chunk) {
        return new Actor(new UUID(5, 5), new UUID(5, 5), "Stranger", false, false, false, chunk);
    }

    private static Trial serverChecks(MinecraftServer server) throws Exception {
        var core = FactionMod.server();
        ServerLevel level = server.overworld();
        Smoke.check("server.started", core != null);
        Hooks.server();
        Hooks.ships(level);
        var home = new BlockPos(8, 100, 8);
        var chunk = Guard.chunk(level, home);
        var founder = new Actor(new UUID(1, 1), new UUID(1, 1), "Founder", false, false, false, chunk);
        level.setBlock(TABLE, ModContent.table().defaultBlockState(), Block.UPDATE_ALL);
        var faction = core.membership.create(founder, Guard.site(level, TABLE), "Smoke Signal " + level.getGameTime(), "", 0x2F6E4F, new byte[0]);
        Smoke.check("faction.created", faction != null);
        Smoke.check("land.claimed", core.realm.claims.count(faction.id) == 1);
        core.territory.change(founder, ToServer.LandAction.FORCE, chunk.world(), List.of(chunk.packed()));
        Smoke.check("protection.stranger", !core.protection.allows(stranger(chunk), chunk, Permission.BUILD));
        Smoke.check("protection.founder", core.protection.allows(founder, chunk, Permission.BUILD));
        for (int x = 0; x < 48; x++) {
            for (int z = 0; z < 16; z++) {
                level.setBlock(new BlockPos(x - 16, 99, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.explode(null, 8, 100, 8, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        Smoke.check("explosion.claimed", level.getBlockState(new BlockPos(8, 99, 8)).is(Blocks.DIRT));
        core.rules.guardExplosions.accept("false");
        level.explode(null, 5.5, 101, 12.5, 3, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        core.rules.guardExplosions.reset();
        Smoke.check("explosion.table", level.getBlockState(TABLE).is(ModContent.table()));
        level.explode(null, -8, 100, 8, 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        Smoke.check("explosion.wilderness", level.getBlockState(new BlockPos(-8, 99, 8)).isAir());
        var piston = new BlockPos(17, 100, 8);
        level.setBlock(new BlockPos(16, 100, 8), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(new BlockPos(15, 100, 8), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        Smoke.check("piston.border", Guard.stopsPiston(level, piston, Direction.WEST, true));
        Smoke.check("fluid.border", Guard.stopsFluid(level, new BlockPos(15, 100, 8), Direction.WEST) && !Guard.stopsFluid(level, new BlockPos(20, 100, 8), Direction.WEST));
        var zombie = ServerShim.zombie(level);
        zombie.setPos(8, 100, 8);
        Smoke.check("mob.griefing", !level.destroyBlock(new BlockPos(8, 99, 8), false, zombie) && level.getBlockState(new BlockPos(8, 99, 8)).is(Blocks.DIRT));
        Smoke.check("mob.wilderness", level.destroyBlock(new BlockPos(20, 99, 8), false, zombie));
        BlockPos flag = new BlockPos(4, 101, 4);
        level.setBlock(flag, ModContent.flag().defaultBlockState(), Block.UPDATE_ALL);
        ModContent.flag().setPlacedBy(level, flag, ModContent.flag().defaultBlockState(), null, net.minecraft.world.item.ItemStack.EMPTY);
        Smoke.check("flag.parts", level.getBlockState(flag.above(4)).is(ModContent.flag()));
        level.removeBlock(flag.above(2), false);
        Smoke.check("flag.removed", level.getBlockState(flag).isAir() && level.getBlockState(flag.above(4)).isAir());
        core.realm.touch();
        FactionMod.save();
        var file = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data/factionfriction/factions.json");
        var loaded = new me.danialisntcool.factionfriction.core.server.StateStore(file).load();
        Smoke.check("state.saved", loaded.factions.containsKey(faction.id) && loaded.claims.count(faction.id) == 1);
        Smoke.check("commands", server.getCommands().getDispatcher().getRoot().getChild("faction") != null);
        level.removeBlock(TABLE, false);
        Smoke.check("table.lifted", faction.table == null && faction.lastTable != null);
        faction.tableBy = 0;
        return new Trial(level, faction.id, founder, stranger(chunk));
    }

    private ServerSmoke() {}
}
