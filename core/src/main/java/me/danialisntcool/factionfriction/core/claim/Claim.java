package me.danialisntcool.factionfriction.core.claim;

import java.util.UUID;

public record Claim(UUID faction, boolean forced) {
    public Claim withForced(boolean value) {
        return new Claim(faction, value);
    }
}
