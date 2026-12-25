package me.danialisntcool.factionfriction.core.model;

import java.util.UUID;

import static me.danialisntcool.factionfriction.core.model.Permission.*;

public final class Rank {
    public static final int NAME_LIMIT = 20;
    public static final int CUSTOM_FLOOR = 1;
    public static final int CUSTOM_CEILING = 899;

    public enum Kind {
        FOUNDER("Founder", 1000, 0xF2C14E, Permission.ALL),
        CO_FOUNDER("Co-Founder", 900, 0xE58F4B, Permission.ALL),
        MILITARY("Military", 500, 0xC8553D, mask(BUILD, INTERACT, CONTAINERS, SIEGE, MACHINES, MESSAGES)),
        CIVILIAN("Civilian", 0, 0x9FB4A2, mask(BUILD, INTERACT)),
        CUSTOM("Rank", 100, 0x7FA8C9, mask(BUILD, INTERACT));

        public final String title;
        public final int weight;
        public final int color;
        public final int permissions;

        Kind(String title, int weight, int color, int permissions) {
            this.title = title;
            this.weight = weight;
            this.color = color;
            this.permissions = permissions;
        }

        public static Kind titled(String name) {
            for (Kind kind : values()) {
                if (kind != CUSTOM && kind.title.equals(name)) {
                    return kind;
                }
            }
            return null;
        }

        public boolean editable() {
            return this == CIVILIAN || this == CUSTOM;
        }

        public boolean removable() {
            return this == CUSTOM;
        }
    }

    public final UUID id;
    public final Kind kind;
    public String name;
    public int color;
    public int weight;
    public int permissions;

    public Rank(UUID id, Kind kind, String name, int color, int weight, int permissions) {
        this.id = id;
        this.kind = kind;
        this.name = name;
        this.color = color & 0xFFFFFF;
        this.weight = weight;
        this.permissions = kind.editable() ? permissions & Permission.ALL : kind.permissions;
    }

    public static Rank standard(Kind kind) {
        return new Rank(UUID.randomUUID(), kind, kind.title, kind.color, kind.weight, kind.permissions);
    }

    public boolean has(Permission permission) {
        return (permissions & permission.bit()) != 0;
    }
}
