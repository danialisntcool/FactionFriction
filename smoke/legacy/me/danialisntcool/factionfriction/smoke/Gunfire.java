package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.Platform;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

final class Gunfire {
    static boolean available() {
        return Platform.get().loaded("tacz");
    }

    private static Object call(Class<?> type, Object target, String name, Object... args) {
        try {
            for (var method : type.getMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                    return method.invoke(target, args);
                }
            }
            throw new NoSuchMethodException(name);
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
    }

    private static Class<?> type(String name) {
        try {
            return Class.forName("com.tacz.guns.api." + name);
        } catch (ClassNotFoundException changed) {
            throw new IllegalStateException(changed);
        }
    }

    private static void loadBreakableBlocks() {
        try {
            call(Class.forName("com.tacz.guns.config.util.AmmoBlockConfigRead"), null, "init");
        } catch (ClassNotFoundException older) {
            return;
        }
    }

    static void draw(ServerPlayer player) {
        loadBreakableBlocks();
        Class<?> builder = type("item.builder.GunItemBuilder");
        Object gun = call(builder, null, "create");
        call(builder, gun, "setId", ResourceLocation.tryParse("tacz:ak47"));
        call(builder, gun, "setAmmoCount", 30);
        call(builder, gun, "setAmmoInBarrel", true);
        player.setItemInHand(InteractionHand.MAIN_HAND, (ItemStack) call(builder, gun, "build"));
        Class<?> operator = type("entity.IGunOperator");
        Supplier<ItemStack> held = player::getMainHandItem;
        call(operator, call(operator, null, "fromLivingEntity", player), "draw", held);
    }

    static Object fire(ServerPlayer player, float pitch, float yaw) {
        Class<?> operator = type("entity.IGunOperator");
        Supplier<Float> up = () -> pitch;
        Supplier<Float> around = () -> yaw;
        return call(operator, call(operator, null, "fromLivingEntity", player), "shoot", up, around);
    }

    static boolean breaks(BlockState state) {
        try {
            return (boolean) call(Class.forName("com.tacz.guns.config.util.AmmoBlockConfigRead"), null, "canDestroy", state);
        } catch (ClassNotFoundException older) {
            return true;
        }
    }

    private Gunfire() {}
}
