package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.server.Guard;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.lang.reflect.Method;
import java.util.function.Predicate;

public final class TaczLink {
    public interface Events {
        void listen(Class<?> event, Predicate<Object> refuses);
    }

    public static void install(Events events) {
        try {
            Class<?> impact = Class.forName("com.tacz.guns.api.event.server.AmmoHitBlockEvent");
            Method level = impact.getMethod("getLevel");
            Method hit = impact.getMethod("getHitResult");
            Method ammo = impact.getMethod("getAmmo");
            events.listen(impact, event -> !Guard.allows((Entity) read(ammo, event), (Level) read(level, event),
                ((BlockHitResult) read(hit, event)).getBlockPos(), Permission.BUILD));
            Class<?> wound = Class.forName("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre");
            Method attacker = wound.getMethod("getAttacker");
            Method victim = wound.getMethod("getHurtEntity");
            events.listen(wound, event -> read(attacker, event) instanceof Entity shooter && read(victim, event) instanceof Entity target
                && Guard.stopsFighting(shooter, target));
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
    }

    private static Object read(Method getter, Object event) {
        try {
            return getter.invoke(event);
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException("A TaCZ event could not be read", changed);
        }
    }

    private TaczLink() {}
}
