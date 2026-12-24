package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.server.Actor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.invoke.MethodHandles;
import java.util.List;
import java.util.UUID;

import static java.lang.invoke.MethodType.methodType;

final class Companions {
    private static final BlockPos CLAIMED_BLOCK = new BlockPos(15, 101, 2);
    private static final BlockPos WILD_BLOCK = new BlockPos(23, 101, 2);
    private static final BlockPos BEARING = new BlockPos(12, 101, 12);
    private static final BlockPos HOME_SHIP = new BlockPos(6, 110, 10);
    private static final BlockPos AWAY_SHIP = new BlockPos(26, 110, 10);

    private static Entity servant;
    private static Entity master;
    private static Vessel home;
    private static Vessel away;

    private record Vessel(UUID id, BlockPos deck) {}

    static void launch(Trial trial) throws Throwable {
        ServerLevel level = trial.level();
        if (Platform.get().loaded("create")) {
            drill(level, CLAIMED_BLOCK);
            drill(level, WILD_BLOCK);
            machine(level, BEARING.below(), "creative_motor", Direction.UP);
            machine(level, BEARING, "mechanical_bearing", Direction.UP);
            level.setBlock(BEARING.above(), Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (Platform.get().loaded("superbwarfare")) {
            var wild = new BlockPos(-12, 99, 2);
            level.setBlock(wild, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
            blast(level, new Vec3(8.5, 100, 8.5));
            blast(level, new Vec3(-11.5, 100, 2.5));
            Smoke.check("superbwarfare.claimed", level.getBlockState(new BlockPos(8, 99, 8)).is(Blocks.DIRT));
            Smoke.check("superbwarfare.wilderness", level.getBlockState(wild).isAir());
        }
        if (Platform.get().loaded("goety")) {
            master = ServerShim.zombie(level);
            master.setPos(8, 101, 5);
            level.addFreshEntity(master);
            servant = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.tryParse("goety:zombie_servant")).create(level);
            servant.setPos(6, 101, 5);
            level.addFreshEntity(servant);
            MethodHandles.publicLookup().findVirtual(Class.forName("com.Polarice3.Goety.api.entities.IOwned"), "setTrueOwner",
                methodType(void.class, LivingEntity.class)).invoke(servant, (LivingEntity) master);
        }
        if (Platform.get().loaded("sable")) {
            home = assemble(level, HOME_SHIP);
            away = assemble(level, AWAY_SHIP);
            Smoke.check("ships.mapped", home.id.equals(Compat.ship(level, home.deck)) && Compat.worldPosition(level, home.deck).closerThan(HOME_SHIP, 2)
                && !home.deck.closerThan(HOME_SHIP, 1000));
            Smoke.check("ships.claim.stranger", !allowed(trial, home, trial.stranger()));
            Smoke.check("ships.claim.founder", allowed(trial, home, trial.founder()));
            Smoke.check("ships.outside.open", allowed(trial, away, trial.stranger()));
        }
    }

    static void settle(Trial trial) {
        ServerLevel level = trial.level();
        var core = FactionMod.server();
        if (Platform.get().loaded("create")) {
            Smoke.check("create.drill.claimed", level.getBlockState(CLAIMED_BLOCK).is(Blocks.DIRT));
            Smoke.check("create.drill.wilderness", level.getBlockState(WILD_BLOCK).isAir());
            var machines = level.getEntitiesOfClass(Entity.class, new AABB(BEARING).inflate(3), Compat::combatant);
            Smoke.check("create.contraption.assembled", !machines.isEmpty());
            Smoke.check("create.contraption.bound", !machines.isEmpty()
                && machines.stream().allMatch(machine -> trial.faction().equals(core.realm.bindings.get(machine.getUUID()))));
            for (BlockPos pos : List.of(BEARING, BEARING.below(), CLAIMED_BLOCK.east(), CLAIMED_BLOCK.east(2), WILD_BLOCK.east(), WILD_BLOCK.east(2))) {
                level.removeBlock(pos, false);
            }
            Smoke.check("create.contraption.released", machines.stream().noneMatch(machine -> core.realm.bindings.containsKey(machine.getUUID())));
        }
        if (Platform.get().loaded("goety")) {
            Smoke.check("goety.owner", Compat.owner(servant) == master && Compat.owner(master) == null);
            servant.discard();
            master.discard();
        }
        if (Platform.get().loaded("sable")) {
            Smoke.check("ships.bound", trial.faction().equals(core.realm.bindings.get(home.id)) && !core.realm.bindings.containsKey(away.id));
            var zombie = ServerShim.zombie(level);
            Smoke.check("ships.claim.griefing", !level.destroyBlock(home.deck, false, zombie) && level.getBlockState(home.deck).is(Blocks.OAK_PLANKS));
            Compat.bind(away.id, trial.faction());
            core.rules.shipsOutside.accept("true");
            Smoke.check("ships.outside.stranger", !allowed(trial, away, trial.stranger()));
            Smoke.check("ships.outside.founder", allowed(trial, away, trial.founder()));
            Smoke.check("ships.outside.griefing", !level.destroyBlock(away.deck, false, zombie));
            core.rules.shipsOutside.reset();
            Smoke.check("ships.outside.released", level.destroyBlock(away.deck, false, zombie) && level.getBlockState(away.deck).isAir());
            core.rules.shipsInClaims.accept("false");
            Smoke.check("ships.claim.optional", allowed(trial, home, trial.stranger()));
            core.rules.shipsInClaims.reset();
        }
    }

    private static boolean allowed(Trial trial, Vessel vessel, Actor actor) {
        return Boolean.TRUE.equals(Compat.shipVerdict(trial.level(), vessel.deck, actor, Permission.BUILD));
    }

    private static void drill(ServerLevel level, BlockPos target) {
        level.setBlock(target, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        machine(level, target.east(), "mechanical_drill", Direction.WEST);
        machine(level, target.east(2), "creative_motor", Direction.WEST);
    }

    private static void machine(ServerLevel level, BlockPos pos, String name, Direction facing) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.tryParse("create:" + name));
        level.setBlock(pos, block.defaultBlockState().setValue(BlockStateProperties.FACING, facing), Block.UPDATE_ALL);
    }

    private static void blast(ServerLevel level, Vec3 center) throws Throwable {
        var type = Class.forName("com.atsuishio.superbwarfare.tools.CustomExplosion$Builder");
        var lookup = MethodHandles.publicLookup();
        var cause = ServerShim.zombie(level);
        cause.setPos(center);
        Object builder = lookup.findConstructor(type, methodType(void.class, Entity.class)).invoke(cause);
        lookup.findVirtual(type, "damage", methodType(type, float.class)).invoke(builder, 40f);
        lookup.findVirtual(type, "radius", methodType(type, float.class)).invoke(builder, 5f);
        lookup.findVirtual(type, "position", methodType(type, Vec3.class)).invoke(builder, center);
        lookup.findVirtual(type, "explode", methodType(void.class)).invoke(builder);
    }

    private static Vessel assemble(ServerLevel level, BlockPos start) throws Throwable {
        var lookup = MethodHandles.publicLookup();
        var ship = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
        var built = Class.forName("dev.ryanhcode.sable.sublevel.ServerSubLevel");
        var bounds = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3i");
        var area = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3ic");
        var pose = Class.forName("dev.ryanhcode.sable.companion.math.Pose3d");
        var view = Class.forName("dev.ryanhcode.sable.companion.math.Pose3dc");
        var blocks = List.of(start, start.east(), start.east(2));
        blocks.forEach(pos -> level.setBlock(pos, Blocks.OAK_PLANKS.defaultBlockState(), Block.UPDATE_ALL));
        Object box = lookup.findConstructor(bounds, methodType(void.class, BlockPos.class, BlockPos.class)).invoke(start, start.east(2));
        Object vessel = lookup.findStatic(Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper"), "assembleBlocks",
            methodType(built, ServerLevel.class, BlockPos.class, Iterable.class, area)).invoke(level, start, blocks, box);
        Object place = lookup.findVirtual(ship, "logicalPose", methodType(pose)).invoke(vessel);
        var deck = (Vec3) lookup.findVirtual(view, "transformPositionInverse", methodType(Vec3.class, Vec3.class)).invoke(place, Vec3.atCenterOf(start));
        return new Vessel((UUID) lookup.findVirtual(ship, "getUniqueId", methodType(UUID.class)).invoke(vessel), BlockPos.containing(deck));
    }

    private Companions() {}
}
