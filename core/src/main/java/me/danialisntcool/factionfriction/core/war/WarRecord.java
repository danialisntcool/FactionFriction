package me.danialisntcool.factionfriction.core.war;

import java.util.UUID;

public record WarRecord(UUID id, War.Outcome outcome, UUID attacker, String attackerName, UUID defender, String defenderName,
                        String reason, int attackWins, int defenseWins, long declaredAt, long endedAt) {}
