package me.danialisntcool.factionfriction.core.server;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Site;

import java.util.List;
import java.util.UUID;

public interface ServerPort {
    enum CampState { STANDING, MISSING, UNLOADED }

    List<Actor> online();

    Actor actor(UUID account);

    void send(UUID account, byte[] payload);

    long ticks();

    long now();

    void force(ChunkRef chunk, boolean enabled);

    boolean worldExists(String world);

    CampState camp(Site site);

    void clearCamp(Site site);

    boolean charge(UUID account, List<String> price, int times);

    void rulesChanged();

    boolean tableStands(Site site);

    Site raiseTable(Site site, int turn, boolean surface);

    Site place(UUID account);

    boolean toggleBypass(UUID account);

    void visit(UUID account, Site site);

    void audit(String text);
}
