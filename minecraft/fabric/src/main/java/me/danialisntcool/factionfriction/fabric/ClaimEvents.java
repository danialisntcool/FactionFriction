package me.danialisntcool.factionfriction.fabric;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.compat.Compat;
import me.danialisntcool.factionfriction.compat.TaczLink;
import me.danialisntcool.factionfriction.server.Guard;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.world.InteractionResult;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Predicate;

final class ClaimEvents {
    static void register() {
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> !Guard.refusesBreaking(player, level, pos));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) ->
            answer(!Guard.contested(level, pos) && Guard.refusesBreaking(player, level, pos)));
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> answer(Guard.refusesUsing(player, level, hit.getBlockPos())));
        UseEntityCallback.EVENT.register((player, level, hand, target, hit) -> answer(Guard.stopsTouching(player, target, false)));
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> answer(Guard.stopsTouching(player, target, true)));
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, player, bound) -> !FactionMod.divertsChat(player, message.signedContent()));
        Compat.install("tacz", () -> TaczLink.install(ClaimEvents::listen));
    }

    private static InteractionResult answer(boolean refused) {
        return refused ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    private static void listen(Class<?> type, Predicate<Object> refuses) {
        try {
            var field = type.getSimpleName().equals("Pre") ? type.getField("PRE") : type.getField("CALLBACK");
            Method cancel = type.getMethod("setCanceled", boolean.class);
            Class<?> listener = null;
            for (Class<?> home = type; home != null && listener == null; home = home.getSuperclass()) {
                for (Class<?> nested : home.getDeclaredClasses()) {
                    if (nested.isInterface() && nested.getMethods().length == 1 && nested.getMethods()[0].getParameterCount() == 1
                        && nested.getMethods()[0].getParameterTypes()[0] == type) {
                        listener = nested;
                    }
                }
            }
            if (listener == null) {
                throw new NoSuchFieldException("No listener for " + type.getName());
            }
            Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {listener}, (self, method, args) -> {
                if (method.getDeclaringClass() == Object.class) {
                    return switch (method.getName()) {
                        case "equals" -> self == args[0];
                        case "hashCode" -> System.identityHashCode(self);
                        default -> ClaimEvents.class.getName();
                    };
                }
                if (refuses.test(args[0])) {
                    cancel.invoke(args[0], true);
                }
                return null;
            });
            register((Event<?>) field.get(null), proxy);
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void register(Event<T> event, Object listener) {
        event.register((T) listener);
    }

    private ClaimEvents() {}
}
