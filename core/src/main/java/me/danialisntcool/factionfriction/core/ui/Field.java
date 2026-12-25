package me.danialisntcool.factionfriction.core.ui;

import java.util.function.IntPredicate;

public final class Field {
    public final int limit;
    private final IntPredicate allowed;
    private String value = "";
    private boolean multiline;
    int cursor;
    int anchor;
    int scroll;

    public Field(int limit, String value) {
        this(limit, value, character -> true);
    }

    public Field(int limit, String value, IntPredicate allowed) {
        this.limit = limit;
        this.allowed = allowed;
        set(value);
    }

    public Field lines() {
        multiline = true;
        return this;
    }

    public String get() {
        return value;
    }

    public void set(String text) {
        value = text.length() > limit ? text.substring(0, limit) : text;
        cursor = value.length();
        anchor = cursor;
        scroll = 0;
    }

    String selected() {
        return value.substring(Math.min(cursor, anchor), Math.max(cursor, anchor));
    }

    void insert(String text) {
        var clean = new StringBuilder();
        text.codePoints().filter(c -> c >= 32 && c != 127 && c != 167 && allowed.test(c) || multiline && c == '\n').forEach(clean::appendCodePoint);
        int start = Math.min(cursor, anchor);
        int end = Math.max(cursor, anchor);
        int room = limit - (value.length() - (end - start));
        String inserted = clean.length() > room ? clean.substring(0, Math.max(0, room)) : clean.toString();
        value = value.substring(0, start) + inserted + value.substring(end);
        cursor = start + inserted.length();
        anchor = cursor;
    }

    void erase(boolean forward, boolean word) {
        if (cursor == anchor) {
            anchor = forward ? step(1, word) : step(-1, word);
        }
        int start = Math.min(cursor, anchor);
        int end = Math.max(cursor, anchor);
        value = value.substring(0, start) + value.substring(end);
        cursor = start;
        anchor = start;
    }

    int step(int direction, boolean word) {
        int at = cursor;
        do {
            if (direction < 0 && at > 0) {
                at = value.offsetByCodePoints(at, -1);
            } else if (direction > 0 && at < value.length()) {
                at = value.offsetByCodePoints(at, 1);
            } else {
                return at;
            }
        } while (word && at > 0 && at < value.length() && value.charAt(direction < 0 ? at - 1 : at) != ' ');
        return at;
    }

    void move(int to, boolean select) {
        cursor = Math.max(0, Math.min(value.length(), to));
        if (!select) {
            anchor = cursor;
        }
    }
}
