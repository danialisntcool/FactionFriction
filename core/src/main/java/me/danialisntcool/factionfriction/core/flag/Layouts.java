package me.danialisntcool.factionfriction.core.flag;

import me.danialisntcool.factionfriction.core.model.FlagArt;

import java.util.Locale;

public enum Layouts {
    PLAIN, BANDS, PALES, HALVES, BISECT, CROSS, NORDIC, SALTIRE, QUARTERS, CHEVRON, BORDER, STRIPES, DISC, RAYS, CHECKS, SASH;

    private static final int S = FlagArt.SIZE;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public int[] paint(int first, int second, int third) {
        int[] art = new int[FlagArt.PIXELS];
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                art[y * S + x] = 0xFF000000 | switch (pick(x, y)) {
                    case 0 -> first;
                    case 1 -> second;
                    default -> third;
                };
            }
        }
        return art;
    }

    private int pick(int x, int y) {
        double cx = x - (S - 1) / 2.0;
        double cy = y - (S - 1) / 2.0;
        return switch (this) {
            case PLAIN -> 0;
            case BANDS -> y < 11 ? 0 : y < 21 ? 1 : 2;
            case PALES -> x < 11 ? 0 : x < 21 ? 1 : 2;
            case HALVES -> y < S / 2 ? 0 : 1;
            case BISECT -> x < y ? 0 : 1;
            case CROSS -> Math.abs(cx) < 3 || Math.abs(cy) < 3 ? 1 : 0;
            case NORDIC -> Math.abs(x - 11.5) < 2 || Math.abs(cy) < 2 ? 2 : Math.abs(x - 11.5) < 4 || Math.abs(cy) < 4 ? 1 : 0;
            case SALTIRE -> Math.abs(cx - cy) < 4 || Math.abs(cx + cy) < 4 ? 1 : 0;
            case QUARTERS -> cx < 0 == cy < 0 ? 0 : 1;
            case CHEVRON -> x < 16 - Math.abs(cy) ? 2 : y < S / 2 ? 0 : 1;
            case BORDER -> x < 3 || y < 3 || x >= S - 3 || y >= S - 3 ? 1 : 0;
            case STRIPES -> (y / 4 & 1) == 0 ? 0 : 1;
            case DISC -> cx * cx + cy * cy < 81 ? 1 : 0;
            case RAYS -> (int) Math.floor((Math.atan2(cy, cx) + Math.PI) / (Math.PI / 8)) % 2 == 0 ? 0 : 1;
            case CHECKS -> (x / 8 + y / 8 & 1) == 0 ? 0 : 1;
            case SASH -> Math.abs(cx + cy) < 5 ? 1 : 0;
        };
    }
}
