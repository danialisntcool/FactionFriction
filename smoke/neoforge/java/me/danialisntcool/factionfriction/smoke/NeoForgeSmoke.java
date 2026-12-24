package me.danialisntcool.factionfriction.smoke;

import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.fml.common.Mod;

@Mod("ffsmoke")
public final class NeoForgeSmoke {
    public NeoForgeSmoke() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> ServerSmoke.serverTick(event.getServer()));
        if (Boolean.getBoolean("ff.smoke.client")) {
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> ClientSmoke.clientTick());
        }
    }
}
