package me.danialisntcool.factionfriction.core.client;

import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToClient;

import java.util.UUID;

public record FactionCard(UUID id, String name, String tag, String motto, int color, int[] flag, String founder, int members,
                          int land, int wins, int losses, long createdAt, Site table) {
    static FactionCard of(ToClient.Card card) {
        return new FactionCard(card.id(), card.name(), card.tag(), card.motto(), card.color(),
            FlagArt.sanitize(FlagArt.decode(card.flag()), card.color()), card.founder(), card.members(), card.land(),
            card.wins(), card.losses(), card.createdAt(), card.table());
    }

    public String texture() {
        return texture(id);
    }

    public static String texture(UUID id) {
        return "flag/" + id;
    }

    public int solid() {
        return 0xFF000000 | color;
    }
}
