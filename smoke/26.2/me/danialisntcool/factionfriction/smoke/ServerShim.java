package me.danialisntcool.factionfriction.smoke;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;

final class ServerShim {
    static Entity zombie(ServerLevel level) {
        return EntityTypes.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
    }

    private ServerShim() {}
}
