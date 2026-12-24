package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.FactionMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.UUID;

import static java.lang.invoke.MethodType.methodType;

final class SableLink implements Compat.Ships, Compat.ServerHook {
    private final Object helper;
    private final MethodHandle containing;
    private final MethodHandle project;
    private final MethodHandle identity;
    private final MethodHandle container;
    private final MethodHandle observe;
    private final MethodHandle pose;
    private final MethodHandle position;
    private final Class<?> observer;

    SableLink() {
        try {
            var lookup = MethodHandles.publicLookup();
            Class<?> companion = Class.forName("dev.ryanhcode.sable.ActiveSableCompanion");
            Class<?> ship = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
            Class<?> containers = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
            Class<?> poses = Class.forName("dev.ryanhcode.sable.companion.math.Pose3d");
            observer = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelObserver");
            helper = lookup.findStaticGetter(Class.forName("dev.ryanhcode.sable.Sable"), "HELPER", companion).invoke();
            containing = lookup.findVirtual(companion, "getContaining", methodType(ship, Level.class, Vec3i.class));
            project = lookup.findVirtual(companion, "projectOutOfSubLevel", methodType(Vec3.class, Level.class, Vec3.class));
            identity = lookup.findVirtual(ship, "getUniqueId", methodType(UUID.class));
            container = lookup.findStatic(containers, "getContainer", methodType(containers, Level.class));
            observe = lookup.findVirtual(containers, "addObserver", methodType(void.class, observer));
            pose = lookup.findVirtual(ship, "logicalPose", methodType(poses));
            position = lookup.findVirtual(poses, "position", methodType(Vector3d.class));
        } catch (Throwable changed) {
            throw new IllegalStateException(changed);
        }
        Compat.ships(this);
    }

    @Override
    public BlockPos worldPosition(Level level, BlockPos pos) {
        try {
            return containing.invoke(helper, level, (Vec3i) pos) == null ? pos
                : BlockPos.containing((Vec3) project.invoke(helper, level, Vec3.atCenterOf(pos)));
        } catch (Throwable failed) {
            throw new IllegalStateException("Ship position could not be read", failed);
        }
    }

    @Override
    public UUID ship(Level level, BlockPos pos) {
        try {
            Object ship = containing.invoke(helper, level, (Vec3i) pos);
            return ship == null ? null : (UUID) identity.invoke(ship);
        } catch (Throwable failed) {
            throw new IllegalStateException("Ship could not be read", failed);
        }
    }

    @Override
    public void started(MinecraftServer server) {
        for (var level : server.getAllLevels()) {
            try {
                Object ships = container.invoke((Level) level);
                if (ships != null) {
                    observe.invoke(ships, Proxy.newProxyInstance(observer.getClassLoader(), new Class<?>[] {observer},
                        (proxy, method, arguments) -> notified(level, proxy, method, arguments)));
                }
            } catch (Throwable changed) {
                FactionMod.LOGGER.warn("New ships will not be bound to factions", changed);
                return;
            }
        }
    }

    private Object notified(Level level, Object proxy, Method method, Object[] arguments) throws Throwable {
        switch (method.getName()) {
            case "onSubLevelAdded" -> {
                Object ship = arguments[0];
                FactionMod.later(() -> added(level, ship));
            }
            case "onSubLevelRemoved" -> {
                if (arguments[1].toString().equals("REMOVED")) {
                    Compat.unbind((UUID) identity.invoke(arguments[0]));
                }
            }
            case "equals" -> {
                return proxy == arguments[0];
            }
            case "hashCode" -> {
                return System.identityHashCode(proxy);
            }
            case "toString" -> {
                return "Faction Friction ship observer";
            }
            default -> {
            }
        }
        return null;
    }

    private void added(Level level, Object ship) {
        try {
            UUID id = (UUID) identity.invoke(ship);
            if (FactionMod.server().realm.bindings.containsKey(id)) {
                return;
            }
            var center = (Vector3d) position.invoke(pose.invoke(ship));
            Compat.bind(id, Compat.builder(level, BlockPos.containing(center.x(), center.y(), center.z())));
        } catch (Throwable failed) {
            FactionMod.LOGGER.warn("A new ship could not be bound to a faction", failed);
        }
    }
}
