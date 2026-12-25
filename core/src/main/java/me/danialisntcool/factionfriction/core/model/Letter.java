package me.danialisntcool.factionfriction.core.model;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class Letter {
    public static final int TITLE_LIMIT = 48;
    public static final int TEXT_LIMIT = 600;

    public enum Kind {
        MESSAGE, ANNOUNCEMENT, SERVER, ALLIANCE, WAR, WAR_CALL, PEACE, NEWS;

        public boolean asks() {
            return this == ALLIANCE || this == WAR_CALL || this == PEACE;
        }

        public boolean written() {
            return this == MESSAGE || this == ANNOUNCEMENT || this == SERVER;
        }
    }

    public enum Status { NONE, OPEN, ACCEPTED, DECLINED, CLOSED }

    public final UUID id;
    public final Kind kind;
    public final UUID from;
    public final String fromName;
    public final UUID to;
    public final String toName;
    public final String author;
    public final long sentAt;
    public final String title;
    public final String text;
    public final List<String> args;
    public final UUID about;
    public Status status;
    public final Set<UUID> readBy = new HashSet<>();

    public Letter(UUID id, Kind kind, UUID from, String fromName, UUID to, String toName, String author, long sentAt,
                  String title, String text, List<String> args, UUID about, Status status) {
        this.id = id;
        this.kind = kind;
        this.from = from;
        this.fromName = fromName;
        this.to = to;
        this.toName = toName;
        this.author = author;
        this.sentAt = sentAt;
        this.title = title;
        this.text = text;
        this.args = List.copyOf(args);
        this.about = about;
        this.status = status;
    }

    public static String clean(String raw, int limit, boolean lines) {
        var kept = new StringBuilder();
        raw.replace("\r\n", "\n").codePoints().filter(c -> c >= 32 && c != 127 && c != 167 || lines && c == '\n').forEach(kept::appendCodePoint);
        String text = kept.toString().replaceAll("\n{3,}", "\n\n").strip();
        return Names.clip(text, limit).strip();
    }
}
