package me.danialisntcool.factionfriction.server;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.ModContent;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import me.danialisntcool.factionfriction.mc.Mc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.UUID;

public final class Guard {
    private static final int OWNER_DEPTH = 6;
    private static final long NOTICE_MILLIS = 1500;
    private static final java.util.Map<UUID, Long> warned = new java.util.HashMap<>();
    private static final int NESTING = 64;
    private static final Entity[] actors = new Entity[NESTING];
    private static final BlockEntity[] machines = new BlockEntity[NESTING];
    private static final BlockPos[] vetted = new BlockPos[NESTING];
    private static final ThreadLocal<ServerPlayer> arriving = new ThreadLocal<>();
    private static int depth;

    private static FactionServer core() {
        return FactionMod.server();
    }

    private static boolean idle(Level level) {
        return core() == null || !(level instanceof ServerLevel);
    }

    public static ChunkRef chunk(Level level, BlockPos pos) {
        BlockPos real = Compat.worldPosition(level, pos);
        return ChunkRef.ofBlock(Mc.dimension(level), real.getX(), real.getZ());
    }

    public static Site site(Level level, BlockPos pos) {
        return new Site(Mc.dimension(level), pos.getX(), pos.getY(), pos.getZ());
    }

    public static ServerPlayer responsible(Entity entity) {
        Entity current = entity;
        for (int depth = 0; current != null && depth < OWNER_DEPTH; depth++) {
            if (current instanceof ServerPlayer player) {
                return player;
            }
            Entity next = null;
            if (current instanceof TraceableEntity traceable) {
                next = traceable.getOwner();
            } else if (current instanceof OwnableEntity ownable) {
                next = ownable.getOwner();
            }
            if (next == null) {
                next = Compat.owner(current);
            }
            if (next == null) {
                next = current.getControllingPassenger();
            }
            if (next == current) {
                return null;
            }
            current = next;
        }
        return null;
    }

    private static boolean decide(Level level, BlockPos pos, ServerPlayer player, Permission need) {
        if (player != null && !FactionMod.bridge().present(player)) {
            UUID owner = core().realm.claims.owner(chunk(level, pos));
            return owner == null || machine(level, player.blockPosition(), pos)
                || core().realm.personas(player.getUUID()).stream().anyMatch(persona -> core().protection.member(persona, owner, need));
        }
        Actor actor = player == null ? null : FactionMod.bridge().describe(player);
        Boolean ship = Compat.shipVerdict(level, pos, actor, need);
        return ship != null ? ship : core().protection.allows(actor, chunk(level, pos), need);
    }

    public static void enter(Entity actor, BlockEntity machine, BlockPos allowed) {
        if (depth < NESTING) {
            actors[depth] = actor;
            machines[depth] = machine;
            vetted[depth] = allowed;
        }
        depth++;
    }

    public static void leave(Object who) {
        int frame = Math.min(depth, NESTING) - 1;
        while (frame >= 0 && actors[frame] != who && machines[frame] != who) {
            frame--;
        }
        if (depth > NESTING) {
            depth--;
        } else if (frame >= 0) {
            drop(frame);
        }
    }

    private static void drop(int frame) {
        while (depth > frame) {
            if (--depth < NESTING) {
                actors[depth] = null;
                machines[depth] = null;
                vetted[depth] = null;
            }
        }
    }

    public static Runnable as(ServerPlayer sender, Runnable work) {
        return () -> {
            enter(sender, null, null);
            try {
                work.run();
            } finally {
                leave(sender);
            }
        };
    }

    public static void packet(ServerPlayer sender) {
        arriving.set(sender);
        if (!elsewhere(sender.level())) {
            enter(sender, null, null);
        }
    }

    public static void packetDone(ServerPlayer sender) {
        arriving.remove();
        if (!elsewhere(sender.level())) {
            leave(sender);
        }
    }

    public static Runnable attributed(Runnable work) {
        ServerPlayer sender = arriving.get();
        return sender == null ? work : as(sender, work);
    }

    public static void resetActions() {
        drop(0);
    }

    private static boolean elsewhere(Level level) {
        return idle(level) || !((ServerLevel) level).getServer().isSameThread();
    }

    private static boolean vetted(BlockPos pos) {
        return current() >= 0 && pos.equals(vetted[current()]);
    }

    public static boolean refusesBreaking(Player player, Level level, BlockPos pos) {
        return !elsewhere(level) && !vetted(pos) && (stronghold(level, pos, level.getBlockState(pos)) || stopsBuilding(player, level, pos));
    }

    public static boolean refusesBuilding(Entity actor, Level level, BlockPos pos) {
        if (elsewhere(level)) {
            return false;
        }
        return actor instanceof Player player ? stopsBuilding(player, level, pos)
            : actor != null && core().rules.guardBlocks.get() && !allows(actor, level, pos, Permission.BUILD);
    }

    public static boolean contested(Level level, BlockPos pos) {
        return !elsewhere(level) && stronghold(level, pos, level.getBlockState(pos));
    }

    public static boolean refusesUsing(Player player, Level level, BlockPos pos) {
        return !elsewhere(level) && player instanceof ServerPlayer actor && stopsUsing(actor, level, pos);
    }

    public static boolean refusesGriefing(Entity mob) {
        return mob instanceof net.minecraft.world.entity.monster.Enemy && !elsewhere(mob.level()) && core().rules.guardGriefing.get()
            && core().protection.claimed(chunk(mob.level(), mob.blockPosition()));
    }

    private static int current() {
        return Math.min(depth, NESTING) - 1;
    }

    private static boolean stronghold(Level level, BlockPos pos, BlockState state) {
        return state.is(ModContent.camp()) || state.is(ModContent.table()) && core().territory.tableOwner(site(level, pos)) != null;
    }

    public static boolean stopsChange(Level level, BlockPos pos, BlockState next) {
        if (depth == 0 || elsewhere(level) || core().realm.factions.isEmpty() || vetted(pos)) {
            return false;
        }
        BlockState old = level.getBlockState(pos);
        if (old.getBlock() == next.getBlock()) {
            return false;
        }
        if (stronghold(level, pos, old)) {
            return true;
        }
        int now = current();
        Entity actor = actors[now];
        if (actor == null) {
            return machines[now] != null && !machine(level, machines[now].getBlockPos(), pos);
        }
        ServerPlayer player = responsible(actor);
        if (player != null) {
            boolean stopped = core().rules.guardBlocks.get() && !decide(level, pos, player, Permission.BUILD);
            if (stopped && player == actor) {
                warn(player, "protected");
            }
            return stopped;
        }
        var machine = Compat.machineOwner(actor);
        if (machine != null) {
            return core().rules.guardBlocks.get() && core().protection.foreign(machine.orElse(null), chunk(level, pos));
        }
        return (actor instanceof net.minecraft.world.entity.projectile.Projectile || actor instanceof net.minecraft.world.entity.monster.Enemy)
            && core().rules.guardGriefing.get() && core().protection.claimed(chunk(level, pos));
    }

    public static boolean stopsSpawning(Level level, Entity entity) {
        if (depth == 0 || elsewhere(level) || !(actors[current()] instanceof ServerPlayer player) || !core().rules.guardBlocks.get() || !placeable(entity)
            || decide(level, entity.blockPosition(), player, Permission.BUILD)) {
            return false;
        }
        warn(player, "protected");
        return true;
    }

    public static boolean allows(Entity actor, Level level, BlockPos pos, Permission need) {
        if (idle(level)) {
            return true;
        }
        ServerPlayer player = responsible(actor);
        return player == null || decide(level, pos, player, need);
    }

    public static boolean stopsFighting(Entity attacker, Entity victim) {
        if (idle(victim.level())) {
            return false;
        }
        ServerPlayer shooter = responsible(attacker);
        if (shooter == null || shooter == victim) {
            return false;
        }
        if (victim instanceof ServerPlayer target) {
            return FactionMod.bridge().present(shooter) && FactionMod.bridge().present(target)
                && !core().protection.mayHurt(FactionMod.bridge().describe(shooter), FactionMod.bridge().describe(target));
        }
        return core().rules.guardEntities.get() && sheltered(victim) && responsible(victim) != shooter
            && !decide(victim.level(), victim.blockPosition(), shooter, Permission.BUILD);
    }

    public static boolean machine(Level level, BlockPos from, BlockPos to) {
        return idle(level) || !core().rules.guardBlocks.get() || core().protection.sameLand(chunk(level, from), chunk(level, to));
    }

    private static void warn(ServerPlayer player, String key) {
        if (player == null || !FactionMod.bridge().present(player)) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = warned.put(player.getUUID(), now);
        if (last == null || now - last > NOTICE_MILLIS) {
            core().sync.notice(player.getUUID(), key, me.danialisntcool.factionfriction.core.net.ToClient.Tone.BAD);
        }
    }

    public static boolean stopsBreaking(ServerPlayer player, BlockPos pos) {
        Level level = player.level();
        if (idle(level)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(ModContent.camp()) && FactionMod.bridge().present(player)) {
            return !core().conflict.campBroken(FactionMod.bridge().describe(player), site(level, pos));
        }
        if (stronghold(level, pos, state)) {
            return !FactionMod.bridge().present(player) || core().wars.guardsTable(FactionMod.bridge().describe(player), site(level, pos));
        }
        return stopsBuilding(player, level, pos);
    }

    public static boolean stopsBuilding(Player player, Level level, BlockPos pos) {
        if (idle(level) || !core().rules.guardBlocks.get() || !(player instanceof ServerPlayer actor)
            || decide(level, pos, actor, Permission.BUILD)) {
            return false;
        }
        warn(actor, "protected");
        return true;
    }

    public static boolean stopsUsing(ServerPlayer player, Level level, BlockPos pos) {
        if (idle(level)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        Compat.touched(player, level, pos);
        if (state.is(ModContent.camp()) || state.is(ModContent.table()) || core().rules.openBlocks.get().contains(Mc.id(state.getBlock()))) {
            return false;
        }
        var entity = level.getBlockEntity(pos);
        boolean container = entity instanceof Container || entity instanceof MenuProvider;
        if (!(container ? core().rules.guardContainers.get() : core().rules.guardUse.get())
            || decide(level, pos, player, container ? Permission.CONTAINERS : Permission.INTERACT)) {
            return false;
        }
        warn(player, "protected");
        return true;
    }

    private static boolean sheltered(Entity entity) {
        return !(entity instanceof net.minecraft.world.entity.monster.Enemy) && !(entity instanceof Player)
            && !(entity instanceof net.minecraft.world.entity.projectile.Projectile)
            && !(entity instanceof net.minecraft.world.entity.item.ItemEntity) && !Compat.combatant(entity);
    }

    private static boolean placeable(Entity entity) {
        return entity instanceof net.minecraft.world.entity.decoration.ArmorStand
            || !(entity instanceof LivingEntity) && entity.isPickable() && sheltered(entity);
    }

    public static boolean stopsTouching(Player player, Entity target, boolean attack) {
        if (idle(target.level()) || !(player instanceof ServerPlayer actor)) {
            return false;
        }
        Boolean machine = Compat.machineVerdict(actor, target);
        if (machine != null) {
            if (!machine) {
                warn(actor, "contraption_protected");
            }
            return !machine;
        }
        if (!core().rules.guardEntities.get() || !sheltered(target) || responsible(target) == actor
            || decide(target.level(), target.blockPosition(), actor, attack ? Permission.BUILD : Permission.INTERACT)) {
            return false;
        }
        warn(actor, "protected");
        return true;
    }

    public static boolean stopsDamage(Entity victim, DamageSource source) {
        if (idle(victim.level())) {
            return false;
        }
        Entity cause = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        ServerPlayer attacker = responsible(cause);
        if (attacker == null) {
            attacker = responsible(source.getDirectEntity());
        }
        if (victim instanceof ServerPlayer target) {
            return attacker != null && attacker != target && FactionMod.bridge().present(attacker) && FactionMod.bridge().present(target)
                && !core().protection.mayHurt(FactionMod.bridge().describe(attacker), FactionMod.bridge().describe(target));
        }
        if (!core().rules.guardEntities.get() || !sheltered(victim)) {
            return false;
        }
        if (attacker != null) {
            return responsible(victim) != attacker && !decide(victim.level(), victim.blockPosition(), attacker, Permission.BUILD);
        }
        return cause != null && !(cause instanceof LivingEntity && !source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION))
            && core().rules.guardExplosions.get() && core().protection.claimed(chunk(victim.level(), victim.blockPosition()));
    }

    public static void died(ServerPlayer victim, DamageSource source) {
        if (core() == null) {
            return;
        }
        ServerPlayer killer = responsible(source.getEntity());
        if (killer == null) {
            killer = responsible(source.getDirectEntity());
        }
        if (killer == null && victim.getKillCredit() instanceof ServerPlayer credited) {
            killer = credited;
        }
        if (killer != null && FactionMod.bridge().present(killer) && FactionMod.bridge().present(victim)) {
            core().conflict.killed(FactionMod.bridge().describe(killer), FactionMod.bridge().describe(victim));
        }
    }

    public static void filterExplosion(Level level, Entity source, Entity indirect, DamageSource damage, List<BlockPos> blocks) {
        if (idle(level) || blocks.isEmpty()) {
            return;
        }
        ServerPlayer found = damage == null ? null : responsible(damage.getEntity());
        if (found == null) {
            found = responsible(indirect);
        }
        ServerPlayer player = found != null ? found : responsible(source);
        boolean guarded = core().rules.guardExplosions.get();
        blocks.removeIf(pos -> stronghold(level, pos, level.getBlockState(pos)) || guarded && !decide(level, pos, player, Permission.BUILD));
    }

    public static boolean stopsDestroying(Level level, BlockPos pos, Entity breaking) {
        if (elsewhere(level)) {
            return false;
        }
        Entity breaker = breaking != null ? breaking : depth == 0 ? null : actors[current()];
        if (breaker == null || vetted(pos)) {
            return false;
        }
        if (stronghold(level, pos, level.getBlockState(pos))) {
            return true;
        }
        ServerPlayer player = responsible(breaker);
        boolean guarded = player == null ? core().rules.guardGriefing.get() : core().rules.guardBlocks.get();
        return guarded && !decide(level, pos, player, Permission.BUILD);
    }

    public static boolean stopsGriefing(Entity mob, BlockPos pos) {
        return !idle(mob.level()) && core().rules.guardGriefing.get() && !decide(mob.level(), pos, responsible(mob), Permission.BUILD);
    }

    public static boolean stopsFluid(Level level, BlockPos to, Direction direction) {
        return !idle(level) && direction.getAxis().isHorizontal() && core().rules.guardFluids.get()
            && !core().protection.sameLand(chunk(level, to.relative(direction.getOpposite())), chunk(level, to));
    }

    public static boolean stopsFire(ServerLevel level, BlockPos pos) {
        if (core() == null || !core().rules.guardFire.get()) {
            return false;
        }
        ChunkRef home = chunk(level, pos);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!core().protection.sameLand(home, chunk(level, pos.relative(side)))) {
                return true;
            }
        }
        return false;
    }

    public static boolean stopsPiston(Level level, BlockPos piston, Direction facing, boolean extending) {
        if (idle(level) || !core().rules.guardPistons.get() || core().realm.claims.world(Mc.dimension(level)).isEmpty()) {
            return false;
        }
        var resolver = new net.minecraft.world.level.block.piston.PistonStructureResolver(level, piston, facing, extending);
        if (!resolver.resolve()) {
            return false;
        }
        ChunkRef home = chunk(level, piston);
        Direction motion = extending ? facing : facing.getOpposite();
        for (BlockPos pos : resolver.getToPush()) {
            if (!core().protection.sameLand(home, chunk(level, pos)) || !core().protection.sameLand(home, chunk(level, pos.relative(motion)))) {
                return true;
            }
        }
        return resolver.getToDestroy().stream().anyMatch(pos -> !core().protection.sameLand(home, chunk(level, pos)));
    }

    public static boolean stopsDispenser(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return core() != null && core().rules.guardBlocks.get() && state.hasProperty(net.minecraft.world.level.block.DispenserBlock.FACING)
            && !core().protection.sameLand(chunk(level, pos),
            chunk(level, pos.relative(state.getValue(net.minecraft.world.level.block.DispenserBlock.FACING))));
    }

    public static boolean friends(Entity first, Entity second) {
        if (first.level().isClientSide()) {
            return Compat.clientFriends(first, second);
        }
        if (idle(first.level()) || !core().rules.friendlyServants.get()) {
            return false;
        }
        ServerPlayer a = responsible(first);
        ServerPlayer b = a == null ? null : responsible(second);
        if (b == null || a == b) {
            return false;
        }
        UUID left = core().realm.factionId(Compat.persona(a));
        UUID right = left == null ? null : core().realm.factionId(Compat.persona(b));
        return core().protection.friends(left, right) && !core().rules.friendlyFire.get();
    }

    private Guard() {}
}
