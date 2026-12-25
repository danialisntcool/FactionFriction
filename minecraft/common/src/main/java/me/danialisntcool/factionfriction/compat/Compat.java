package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.Platform;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.server.Actor;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Compat {
    public interface Ships {
        BlockPos worldPosition(Level level, BlockPos pos);

        UUID ship(Level level, BlockPos pos);
    }

    public interface Owners {
        Entity owner(Entity entity);
    }

    public interface Machines {
        UUID contraption(Entity entity);
    }

    public interface Personas {
        UUID persona(ServerPlayer player);
    }

    public interface ServerHook {
        default void started(MinecraftServer server) {}

        default void second(FactionServer server) {}

        default void stopped() {}
    }

    private record Touch(UUID account, Level level, BlockPos pos, long at) {}

    private static final int TOUCH_LIMIT = 64;
    private static final int TOUCH_TICKS = 100;
    private static final double TOUCH_REACH = 24;
    private static final java.util.ArrayDeque<Touch> touches = new java.util.ArrayDeque<>();
    private static java.util.function.BiPredicate<Entity, Entity> clientFriends = (first, second) -> false;
    private static final List<Owners> owners = new ArrayList<>();
    private static final List<ServerHook> hooks = new ArrayList<>();
    private static Ships ships;
    private static Machines machines;
    private static Personas personas;

    public static void install(String mod, Runnable integration) {
        if (!Platform.get().loaded(mod)) {
            return;
        }
        try {
            integration.run();
            FactionMod.LOGGER.info("Integration with {} is active", mod);
        } catch (LinkageError | RuntimeException incompatible) {
            FactionMod.LOGGER.warn("Integration with {} is unavailable for this version", mod, incompatible);
        }
    }

    public static void common() {
        var webMaps = new WebMaps();
        hooks.add(webMaps);
        install("bluemap", () -> webMaps.add(new BlueMapLink()));
        install("squaremap", () -> webMaps.add(new SquaremapLink()));
        install("pl3xmap", () -> webMaps.add(new Pl3xMapLink()));
        install("dynmap", () -> webMaps.add(new DynmapLink()));
        install("goety", () -> owners.add(new GoetyLink()));
        install("switchy", () -> hooks.add(new SwitchyLink()));
        install("create", CreateLink::install);
        install("sable", () -> hooks.add(new SableLink()));
    }

    public static void ships(Ships integration) {
        ships = integration;
    }

    public static void machines(Machines integration) {
        machines = integration;
    }

    public static void personas(Personas integration) {
        personas = integration;
    }

    public static void owners(Owners integration) {
        owners.add(integration);
    }

    public static void hook(ServerHook hook) {
        hooks.add(hook);
    }

    public static UUID persona(ServerPlayer player) {
        var server = FactionMod.server();
        return personas == null || server != null && !server.rules.switchyProfiles.get() ? player.getUUID() : personas.persona(player);
    }

    public static BlockPos worldPosition(Level level, BlockPos pos) {
        return ships == null ? pos : ships.worldPosition(level, pos);
    }

    public static boolean shipsActive() {
        return ships != null;
    }

    public static UUID ship(Level level, BlockPos pos) {
        return ships == null ? null : ships.ship(level, pos);
    }

    public static Boolean shipVerdict(Level level, BlockPos pos, Actor actor, Permission need) {
        UUID ship = ship(level, pos);
        if (ship == null) {
            return null;
        }
        var server = FactionMod.server();
        var land = me.danialisntcool.factionfriction.server.Guard.chunk(level, pos);
        UUID owner = server.realm.bindings.get(ship);
        if (server.protection.claimed(land)) {
            return !server.rules.shipsInClaims.get() || server.protection.allows(actor, land, need)
                || owner != null && server.protection.controls(actor, owner, need);
        }
        return !server.rules.shipsOutside.get() || server.protection.controls(actor, owner, need);
    }

    public static Entity owner(Entity entity) {
        for (Owners integration : owners) {
            Entity owner = integration.owner(entity);
            if (owner != null) {
                return owner;
            }
        }
        return null;
    }

    public static boolean combatant(Entity entity) {
        return machines != null && machines.contraption(entity) != null;
    }

    public static java.util.Optional<UUID> machineOwner(Entity entity) {
        UUID machine = machines == null ? null : machines.contraption(entity);
        return machine == null ? null : java.util.Optional.ofNullable(FactionMod.server().realm.bindings.get(machine));
    }

    public static Boolean machineVerdict(ServerPlayer player, Entity entity) {
        UUID machine = machines == null ? null : machines.contraption(entity);
        var server = FactionMod.server();
        if (machine == null || !server.rules.bindContraptions.get() || !server.rules.guardContraptions.get()) {
            return null;
        }
        UUID owner = server.realm.bindings.get(machine);
        return owner == null ? null : server.protection.controls(FactionMod.bridge().describe(player), owner, Permission.MACHINES);
    }

    public static void bind(UUID entity, UUID faction) {
        var server = FactionMod.server();
        if (server != null && faction != null && !faction.equals(server.realm.bindings.put(entity, faction))) {
            server.realm.touch();
        }
    }

    public static void unbind(UUID entity) {
        var server = FactionMod.server();
        if (server != null && server.realm.bindings.remove(entity) != null) {
            server.realm.touch();
        }
    }

    public static void touched(ServerPlayer player, Level level, BlockPos pos) {
        if (machines != null || ships != null) {
            touches.addFirst(new Touch(player.getUUID(), level, pos.immutable(), level.getGameTime()));
            while (touches.size() > TOUCH_LIMIT) {
                touches.removeLast();
            }
        }
    }

    public static UUID builder(Level level, BlockPos pos) {
        var server = FactionMod.server();
        for (Touch touch : touches) {
            if (touch.level == level && level.getGameTime() - touch.at < TOUCH_TICKS && worldPosition(level, touch.pos).closerThan(pos, TOUCH_REACH)) {
                ServerPlayer player = FactionMod.bridge().minecraft().getPlayerList().getPlayer(touch.account);
                UUID faction = player == null ? null : server.realm.factionId(persona(player));
                if (faction != null) {
                    return faction;
                }
            }
        }
        return server.realm.claims.owner(me.danialisntcool.factionfriction.server.Guard.chunk(level, pos));
    }

    public static void clientFriends(java.util.function.BiPredicate<Entity, Entity> test) {
        clientFriends = test;
    }

    public static boolean clientFriends(Entity first, Entity second) {
        return clientFriends.test(first, second);
    }

    public static void serverStarted(MinecraftServer server) {
        hooks.forEach(hook -> hook.started(server));
    }

    public static void second(FactionServer server) {
        hooks.forEach(hook -> hook.second(server));
    }

    public static void serverStopped() {
        hooks.forEach(ServerHook::stopped);
        touches.clear();
    }

    private Compat() {}
}
