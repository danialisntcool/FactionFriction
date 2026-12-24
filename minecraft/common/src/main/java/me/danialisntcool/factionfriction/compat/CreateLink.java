package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.lang.reflect.Field;
import java.util.UUID;

public final class CreateLink {
    private static Class<?> contraption;
    private static Class<?> carriage;
    private static Field train;

    static void install() {
        try {
            contraption = Class.forName("com.simibubi.create.content.contraptions.AbstractContraptionEntity");
            carriage = Class.forName("com.simibubi.create.content.trains.entity.CarriageContraptionEntity");
            train = carriage.getField("trainId");
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
        Compat.machines(CreateLink::key);
    }

    private static UUID key(Entity entity) {
        if (!contraption.isInstance(entity)) {
            return null;
        }
        if (carriage.isInstance(entity)) {
            try {
                UUID id = (UUID) train.get(entity);
                return id == null ? entity.getUUID() : id;
            } catch (IllegalAccessException hidden) {
                return entity.getUUID();
            }
        }
        return entity.getUUID();
    }

    private static boolean active() {
        return contraption != null && FactionMod.server() != null && FactionMod.server().rules.bindContraptions.get();
    }

    public static void ticked(Entity entity) {
        if (entity.level().isClientSide() || !active()) {
            return;
        }
        var bindings = FactionMod.server().realm.bindings;
        UUID key = key(entity);
        if (key != null && !bindings.containsKey(key) && entity.tickCount <= 2) {
            Compat.bind(key, Compat.builder(entity.level(), entity.blockPosition()));
        }
    }

    public static void discarded(Entity entity) {
        if (!entity.level().isClientSide() && active() && !carriage.isInstance(entity)) {
            Compat.unbind(entity.getUUID());
        }
    }

    public static boolean trespasses(Entity entity, BlockPos pos) {
        return !entity.level().isClientSide() && active() && FactionMod.server().rules.guardBlocks.get()
            && FactionMod.server().protection.foreign(FactionMod.server().realm.bindings.get(key(entity)), Guard.chunk(entity.level(), pos));
    }

    public static boolean drillTrespasses(Level level, BlockPos machine, BlockPos target) {
        return level != null && !level.isClientSide() && target != null && !Guard.machine(level, machine, target);
    }

    private CreateLink() {}
}
