package me.danialisntcool.factionfriction.smoke;

import me.danialisntcool.factionfriction.core.server.Actor;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

record Trial(ServerLevel level, UUID faction, Actor founder, Actor stranger) {}
