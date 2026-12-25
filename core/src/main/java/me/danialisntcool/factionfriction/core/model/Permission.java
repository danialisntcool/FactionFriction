package me.danialisntcool.factionfriction.core.model;

import java.util.Locale;

public enum Permission {
    BUILD,
    INTERACT,
    CONTAINERS,
    CLAIM,
    FORCE_LOAD,
    INVITE,
    KICK,
    ASSIGN_RANKS,
    EDIT_RANKS,
    EDIT_FACTION,
    DIPLOMACY,
    SIEGE,
    MACHINES,
    MESSAGES;

    public static final int ALL = (1 << values().length) - 1;

    public int bit() {
        return 1 << ordinal();
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static int mask(Permission... permissions) {
        int mask = 0;
        for (Permission permission : permissions) {
            mask |= permission.bit();
        }
        return mask;
    }
}
