package me.danialisntcool.factionfriction.core.model;

public final class Clock {
    private static final int HOUR = 3600;

    public static String text(long seconds) {
        long left = Math.max(0, seconds);
        String tail = two(left % HOUR / 60) + ":" + two(left % 60);
        return left >= HOUR ? left / HOUR + ":" + tail : left / 60 + ":" + two(left % 60);
    }

    private static String two(long value) {
        return value < 10 ? "0" + value : Long.toString(value);
    }

    private Clock() {}
}
