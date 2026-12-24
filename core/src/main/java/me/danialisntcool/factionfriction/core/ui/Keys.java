package me.danialisntcool.factionfriction.core.ui;

public final class Keys {
    public static final int SPACE = 32;
    public static final int A = 65;
    public static final int C = 67;
    public static final int V = 86;
    public static final int X = 88;
    public static final int Y = 89;
    public static final int Z = 90;
    public static final int ESCAPE = 256;
    public static final int ENTER = 257;
    public static final int TAB = 258;
    public static final int BACKSPACE = 259;
    public static final int DELETE = 261;
    public static final int RIGHT = 262;
    public static final int LEFT = 263;
    public static final int DOWN = 264;
    public static final int UP = 265;
    public static final int HOME = 268;
    public static final int END = 269;
    public static final int PAD_ENTER = 335;
    public static final int SHIFT = 1;
    public static final int CONTROL = 2;
    public static final int COMMAND = 8;

    public static boolean command(int modifiers) {
        return (modifiers & (CONTROL | COMMAND)) != 0;
    }

    private Keys() {}
}
