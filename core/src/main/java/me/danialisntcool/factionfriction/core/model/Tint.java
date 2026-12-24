package me.danialisntcool.factionfriction.core.model;

public final class Tint {
    private static final int VISIBLE = 165;

    public static int legible(int color) {
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        int brightness = (r * 299 + g * 587 + b * 114) / 1000;
        if (brightness >= VISIBLE * 2 / 3) {
            return color & 0xFFFFFF;
        }
        int peak = Math.max(1, Math.max(r, Math.max(g, b)));
        double scale = Math.min(255.0 / peak, VISIBLE * 2.0 / 3 / Math.max(1, brightness));
        r = (int) Math.min(255, r * scale);
        g = (int) Math.min(255, g * scale);
        b = (int) Math.min(255, b * scale);
        int missing = Math.max(0, VISIBLE * 2 / 3 - (r * 299 + g * 587 + b * 114) / 1000);
        return Math.min(255, r + missing) << 16 | Math.min(255, g + missing) << 8 | Math.min(255, b + missing);
    }

    private Tint() {}
}
