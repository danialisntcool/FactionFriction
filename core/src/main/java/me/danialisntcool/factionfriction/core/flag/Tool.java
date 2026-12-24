package me.danialisntcool.factionfriction.core.flag;

import java.util.Locale;

public enum Tool {
    PENCIL(true), ERASER(true), FILL(false), LINE(true), RECTANGLE(true), ELLIPSE(true), GRADIENT(false), SPRAY(true),
    REPLACE(false), PICKER(false), SELECT(false), EMBLEM(false), LETTERS(false);

    public final boolean sized;

    Tool(boolean sized) {
        this.sized = sized;
    }

    public boolean shape() {
        return this == LINE || this == RECTANGLE || this == ELLIPSE || this == GRADIENT;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
