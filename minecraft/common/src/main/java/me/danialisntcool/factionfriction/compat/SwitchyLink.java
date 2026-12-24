package me.danialisntcool.factionfriction.compat;

import me.danialisntcool.factionfriction.FactionMod;
import me.danialisntcool.factionfriction.core.server.FactionServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class SwitchyLink implements Compat.ServerHook, Compat.Personas {
    private final MethodHandle data;
    private final MethodHandle current;
    private final MethodHandle names;
    private final Map<UUID, UUID> active = new HashMap<>();

    SwitchyLink() {
        try {
            var lookup = MethodHandles.publicLookup();
            Class<?> player = Class.forName("dev.sisby.switchy.duck.SwitchyPlayer");
            Class<?> profiles = Class.forName("dev.sisby.switchy.data.SwitchyPlayerData");
            data = lookup.unreflect(player.getMethod("switchy$getPlayerData"));
            current = lookup.unreflect(profiles.getMethod("current"));
            names = lookup.unreflect(profiles.getMethod("keySet"));
        } catch (ReflectiveOperationException changed) {
            throw new IllegalStateException(changed);
        }
        Compat.personas(this);
    }

    @Override
    @SuppressWarnings("unchecked")
    public UUID persona(ServerPlayer player) {
        UUID account = player.getUUID();
        var server = FactionMod.server();
        try {
            Object profiles = data.invoke(player);
            return profiles == null || server == null ? account
                : server.personas.persona(account, (String) current.invoke(profiles), (Set<String>) names.invoke(profiles));
        } catch (Throwable failed) {
            throw new IllegalStateException("Switchy profile could not be read", failed);
        }
    }

    @Override
    public void second(FactionServer server) {
        for (var actor : server.port.online()) {
            UUID before = active.put(actor.account(), actor.persona());
            if (before != null && !before.equals(actor.persona())) {
                server.personaChanged(actor.account(), before);
            }
        }
    }

    @Override
    public void stopped() {
        active.clear();
    }
}
