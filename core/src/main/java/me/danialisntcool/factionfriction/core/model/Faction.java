package me.danialisntcool.factionfriction.core.model;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Faction {
    public static final int MOTTO_LIMIT = 80;

    public final UUID id;
    public final long createdAt;
    public String name;
    public String tag;
    public String motto = "";
    public int color;
    public int[] flag;
    public UUID founder;
    public Site table;
    public long shieldUntil;
    public long activeSeconds;
    public int wins;
    public int losses;
    public int bonusLand;
    public int tableDamage;
    public Site lastTable;
    public int lastTurn;
    public long tableBy;
    public long activeAt;
    public final ArrayDeque<Letter> inbox = new ArrayDeque<>();
    public final Map<UUID, Member> members = new LinkedHashMap<>();
    public final Map<UUID, Rank> ranks = new LinkedHashMap<>();
    public final Set<UUID> offers = new HashSet<>();

    public Faction(UUID id, String name, String tag, int color, int[] flag, long createdAt) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.color = color & 0xFFFFFF;
        this.flag = flag;
        this.createdAt = createdAt;
        this.activeAt = createdAt;
    }

    public static Faction found(UUID id, String name, String tag, int color, int[] flag, Member founder, long now) {
        var faction = new Faction(id, name, tag, color, flag, now);
        for (Rank.Kind kind : Rank.Kind.values()) {
            if (kind != Rank.Kind.CUSTOM) {
                Rank rank = Rank.standard(kind);
                faction.ranks.put(rank.id, rank);
            }
        }
        founder.rank = faction.standard(Rank.Kind.FOUNDER).id;
        faction.founder = founder.persona;
        faction.members.put(founder.persona, founder);
        return faction;
    }

    public Rank standard(Rank.Kind kind) {
        for (Rank rank : ranks.values()) {
            if (rank.kind == kind) {
                return rank;
            }
        }
        Rank created = Rank.standard(kind);
        ranks.put(created.id, created);
        return created;
    }

    public Rank rankOf(UUID persona) {
        Member member = members.get(persona);
        if (member == null) {
            return null;
        }
        if (persona.equals(founder)) {
            return standard(Rank.Kind.FOUNDER);
        }
        Rank rank = ranks.get(member.rank);
        return rank == null ? standard(Rank.Kind.CIVILIAN) : rank;
    }

    public boolean permits(UUID persona, Permission permission) {
        Rank rank = rankOf(persona);
        return rank != null && rank.has(permission);
    }

    public List<Rank> orderedRanks() {
        return ranks.values().stream()
            .sorted(Comparator.comparingInt((Rank rank) -> -rank.weight).thenComparing(rank -> rank.name)).toList();
    }

    public long customRanks() {
        return ranks.values().stream().filter(rank -> rank.kind == Rank.Kind.CUSTOM).count();
    }

    public Site home() {
        return table != null ? table : lastTable;
    }

    public Collection<Member> roster() {
        return members.values();
    }
}
