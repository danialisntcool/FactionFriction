package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.claim.ClaimBook;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Member;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.war.Siege;
import me.danialisntcool.factionfriction.core.war.SiegeRecord;
import me.danialisntcool.factionfriction.core.war.War;
import me.danialisntcool.factionfriction.core.war.WarRecord;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class Realm {
    public static final int LOG_LIMIT = 40;

    public final Map<UUID, Faction> factions = new LinkedHashMap<>();
    public final ClaimBook claims = new ClaimBook();
    public final Map<UUID, Siege> sieges = new LinkedHashMap<>();
    public final Map<Site, UUID> pendingCamps = new HashMap<>();
    public final Map<UUID, War> wars = new LinkedHashMap<>();
    public final ArrayDeque<SiegeRecord> log = new ArrayDeque<>();
    public final ArrayDeque<WarRecord> warLog = new ArrayDeque<>();
    public final Map<String, Long> cooldowns = new HashMap<>();
    public final Map<UUID, UUID> bindings = new HashMap<>();
    public final Map<UUID, Map<String, UUID>> profiles = new HashMap<>();
    public final Map<UUID, String> retired = new HashMap<>();
    public long heartbeat;
    private final Map<UUID, UUID> membership = new HashMap<>();
    private boolean dirty;

    public void add(Faction faction) {
        factions.put(faction.id, faction);
        for (Member member : faction.members.values()) {
            membership.put(member.persona, faction.id);
        }
        touch();
    }

    public void drop(Faction faction) {
        factions.remove(faction.id);
        faction.members.keySet().forEach(membership::remove);
        factions.values().forEach(other -> other.offers.remove(faction.id));
        pendingCamps.values().removeIf(faction.id::equals);
        bindings.values().removeIf(faction.id::equals);
        cooldowns.keySet().removeIf(key -> key.contains(faction.id.toString()));
        touch();
    }

    public void join(Faction faction, Member member) {
        faction.members.put(member.persona, member);
        membership.put(member.persona, faction.id);
        touch();
    }

    public void leave(Faction faction, UUID persona) {
        faction.members.remove(persona);
        membership.remove(persona);
        touch();
    }

    public Faction faction(UUID id) {
        return id == null ? null : factions.get(id);
    }

    public UUID factionId(UUID persona) {
        return persona == null ? null : membership.get(persona);
    }

    public Collection<UUID> personas(UUID account) {
        var personas = new java.util.HashSet<>(profiles.getOrDefault(account, Map.of()).values());
        personas.add(account);
        return personas;
    }

    public Faction factionOf(UUID persona) {
        return faction(factionId(persona));
    }

    public Faction named(String name) {
        return factions.values().stream().filter(faction -> faction.name.equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    public Faction tagged(String tag) {
        return factions.values().stream().filter(faction -> faction.tag.equalsIgnoreCase(tag)).findFirst().orElse(null);
    }

    public boolean allied(UUID first, UUID second) {
        if (first == null || second == null || first.equals(second)) {
            return false;
        }
        Faction a = faction(first);
        Faction b = faction(second);
        return a != null && b != null && a.offers.contains(second) && b.offers.contains(first);
    }

    public List<Faction> allies(UUID id) {
        return factions.values().stream().filter(other -> allied(id, other.id)).toList();
    }

    public Collection<Siege> siegesOf(UUID faction) {
        return sieges.values().stream().filter(siege -> siege.involves(faction)).toList();
    }

    public Siege siegeAt(Site camp) {
        return sieges.values().stream().filter(siege -> siege.camp.equals(camp)).findFirst().orElse(null);
    }

    public void remember(SiegeRecord record) {
        log.addFirst(record);
        while (log.size() > LOG_LIMIT) {
            log.removeLast();
        }
        touch();
    }

    public void touch() {
        dirty = true;
    }

    public boolean takeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }

    public boolean isDirty() {
        return dirty;
    }
}
