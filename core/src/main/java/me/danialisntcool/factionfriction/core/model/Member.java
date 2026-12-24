package me.danialisntcool.factionfriction.core.model;

import java.util.UUID;

public final class Member {
    public final UUID persona;
    public final UUID account;
    public String name;
    public UUID rank;
    public final long joinedAt;
    public long lastSeen;

    public Member(UUID persona, UUID account, String name, UUID rank, long joinedAt, long lastSeen) {
        this.persona = persona;
        this.account = account;
        this.name = name;
        this.rank = rank;
        this.joinedAt = joinedAt;
        this.lastSeen = lastSeen;
    }
}
