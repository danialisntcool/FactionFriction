package me.danialisntcool.factionfriction.core.war;

import java.util.UUID;

public record SiegeRecord(UUID id, Siege.Outcome outcome, UUID attacker, String attackerName, UUID defender,
                          String defenderName, int attackScore, int defenseScore, String world, int x, int z, long endedAt) {}
