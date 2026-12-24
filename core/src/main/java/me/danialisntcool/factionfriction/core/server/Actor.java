package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.ChunkRef;

import java.util.UUID;

public record Actor(UUID account, UUID persona, String name, boolean operator, boolean bypass, boolean spectator, ChunkRef chunk) {}
