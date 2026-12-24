package me.danialisntcool.factionfriction.compat;

import net.minecraft.world.entity.Entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;

final class GoetyLink implements Compat.Owners {
    private final Class<?> owned;
    private final MethodHandle trueOwner;

    GoetyLink() {
        try {
            owned = Class.forName("com.Polarice3.Goety.api.entities.IOwned");
            trueOwner = MethodHandles.publicLookup().unreflect(owned.getMethod("getTrueOwner"));
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
    }

    @Override
    public Entity owner(Entity entity) {
        if (!owned.isInstance(entity)) {
            return null;
        }
        try {
            return (Entity) trueOwner.invoke(entity);
        } catch (Throwable failed) {
            throw new IllegalStateException(failed);
        }
    }
}
