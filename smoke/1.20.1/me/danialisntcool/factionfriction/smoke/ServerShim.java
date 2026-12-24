package me.danialisntcool.factionfriction.smoke;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

final class ServerShim {
    static Entity zombie(ServerLevel level) {
        return EntityType.ZOMBIE.create(level);
    }

    private ServerShim() {}
}
