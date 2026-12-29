package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class FakePort implements ServerPort {
    static final String WORLD = "minecraft:overworld";

    final Map<UUID, Actor> actors = new LinkedHashMap<>();
    final Map<UUID, List<ToClient>> inbox = new HashMap<>();
    final Set<ChunkRef> forced = new HashSet<>();
    final Set<Site> camps = new HashSet<>();
    final Set<Site> tables = new HashSet<>();
    final List<String> audit = new ArrayList<>();
    long ticks;
    long now = 1_000_000_000L;
    int wallet = Integer.MAX_VALUE;

    Actor join(String name, int x, int z) {
        UUID id = UUID.nameUUIDFromBytes(name.getBytes());
        return put(new Actor(id, id, name, false, false, false, new ChunkRef(WORLD, x, z)));
    }

    Actor put(Actor actor) {
        actors.put(actor.account(), actor);
        return actor;
    }

    Actor move(Actor actor, int x, int z) {
        return put(new Actor(actor.account(), actor.persona(), actor.name(), actor.operator(), actor.bypass(), actor.spectator(),
            new ChunkRef(WORLD, x, z)));
    }

    List<String> notices(Actor actor) {
        return inbox.getOrDefault(actor.account(), List.of()).stream().filter(ToClient.Notice.class::isInstance)
            .map(message -> ((ToClient.Notice) message).key()).toList();
    }

    <T extends ToClient> T last(Actor actor, Class<T> type) {
        return inbox.getOrDefault(actor.account(), List.of()).stream().filter(type::isInstance).map(type::cast)
            .reduce((first, second) -> second).orElse(null);
    }

    public List<Actor> online() { return List.copyOf(actors.values()); }

    public Actor actor(UUID account) { return actors.get(account); }

    public void send(UUID account, byte[] payload) {
        inbox.computeIfAbsent(account, key -> new ArrayList<>()).add(ToClient.decode(payload));
    }

    public long ticks() { return ticks; }

    public long now() { return now; }

    public void force(ChunkRef chunk, boolean enabled) {
        if (enabled) forced.add(chunk); else forced.remove(chunk);
    }

    public boolean worldExists(String world) { return world.equals(WORLD); }

    public CampState camp(Site site) { return camps.contains(site) ? CampState.STANDING : CampState.MISSING; }

    public void clearCamp(Site site) { camps.remove(site); }

    public boolean charge(UUID account, List<String> price, int times) {
        if (price.isEmpty()) return true;
        if (wallet < times) return false;
        wallet -= times;
        return true;
    }

    public void rulesChanged() {}

    public boolean tableStands(Site site) { return tables.contains(site); }

    public Site raiseTable(Site site, int turn, boolean surface) {
        var spot = surface ? new Site(site.world(), site.x(), 70, site.z()) : site;
        tables.add(spot);
        return spot;
    }

    public Site place(UUID account) {
        Actor actor = actors.get(account);
        return actor == null ? null : new Site(WORLD, actor.chunk().centerX(), 64, actor.chunk().centerZ());
    }

    public boolean toggleBypass(UUID account) {
        Actor old = actors.get(account);
        put(new Actor(account, old.persona(), old.name(), old.operator(), !old.bypass(), old.spectator(), old.chunk()));
        return !old.bypass();
    }

    public void visit(UUID account, Site site) { move(actors.get(account), site.chunk().x(), site.chunk().z()); }

    public void audit(String text) { audit.add(text); }

    Site table(Actor actor) {
        var site = new Site(WORLD, actor.chunk().x() * 16 + 8, 64, actor.chunk().z() * 16 + 8);
        tables.add(site);
        return site;
    }

    Actor operator(Actor actor) {
        return put(new Actor(actor.account(), actor.persona(), actor.name(), true, actor.bypass(), actor.spectator(), actor.chunk()));
    }
}
