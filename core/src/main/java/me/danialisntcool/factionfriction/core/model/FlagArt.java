package me.danialisntcool.factionfriction.core.model;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

public final class FlagArt {
    public static final int SIZE = 32;
    public static final int PIXELS = SIZE * SIZE;
    private static final int OPAQUE = 0xFF000000;
    private static final int ENCODED_LIMIT = PIXELS * 5 + 1024;

    public static int[] blank() {
        return new int[PIXELS];
    }

    public static int[] standard(int color) {
        int[] art = new int[PIXELS];
        int base = OPAQUE | color & 0xFFFFFF;
        int dark = shade(base, 0.62f);
        int light = 0xFFF3EAD3;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int diagonal = x - y;
                art[y * SIZE + x] = Math.abs(diagonal) <= 3 ? light : diagonal > 0 ? base : dark;
            }
        }
        return art;
    }

    public static int[] sanitize(int[] art, int fallback) {
        if (art == null || art.length != PIXELS) {
            return standard(fallback);
        }
        int[] clean = new int[PIXELS];
        for (int i = 0; i < PIXELS; i++) {
            clean[i] = art[i] >>> 24 < 128 ? 0 : OPAQUE | art[i];
        }
        return clean;
    }

    public static boolean isEmpty(int[] art) {
        return Arrays.stream(art).allMatch(pixel -> pixel >>> 24 == 0);
    }

    public static int shade(int argb, float factor) {
        int r = clamp((int) ((argb >> 16 & 255) * factor));
        int g = clamp((int) ((argb >> 8 & 255) * factor));
        int b = clamp((int) ((argb & 255) * factor));
        return argb & OPAQUE | r << 16 | g << 8 | b;
    }

    private static int clamp(int channel) {
        return Math.max(0, Math.min(255, channel));
    }

    public static byte[] encode(int[] art) {
        Map<Integer, Integer> palette = new LinkedHashMap<>();
        for (int pixel : art) {
            palette.putIfAbsent(pixel, palette.size());
            if (palette.size() > 256) {
                break;
            }
        }
        byte[] raw;
        if (palette.size() <= 256) {
            raw = new byte[2 + palette.size() * 4 + PIXELS];
            raw[0] = 1;
            raw[1] = (byte) (palette.size() - 1);
            int at = 2;
            for (int color : palette.keySet()) {
                at = putInt(raw, at, color);
            }
            for (int pixel : art) {
                raw[at++] = (byte) (int) palette.get(pixel);
            }
        } else {
            raw = new byte[1 + PIXELS * 4];
            int at = 1;
            for (int pixel : art) {
                at = putInt(raw, at, pixel);
            }
        }
        var deflater = new Deflater(Deflater.BEST_COMPRESSION);
        try {
            deflater.setInput(raw);
            deflater.finish();
            var out = new ByteArrayOutputStream(512);
            byte[] buffer = new byte[1024];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    public static int[] decode(byte[] encoded) {
        byte[] raw = new byte[ENCODED_LIMIT];
        int length = 0;
        var inflater = new Inflater();
        try {
            inflater.setInput(encoded);
            while (!inflater.finished() && length < raw.length) {
                int read = inflater.inflate(raw, length, raw.length - length);
                if (read == 0) {
                    break;
                }
                length += read;
            }
        } catch (DataFormatException invalid) {
            return null;
        } finally {
            inflater.end();
        }
        int[] art = new int[PIXELS];
        if (length > 2 && raw[0] == 1) {
            int colors = (raw[1] & 255) + 1;
            if (length != 2 + colors * 4 + PIXELS) {
                return null;
            }
            for (int i = 0; i < PIXELS; i++) {
                int index = raw[2 + colors * 4 + i] & 255;
                if (index >= colors) {
                    return null;
                }
                art[i] = getInt(raw, 2 + index * 4);
            }
            return art;
        }
        if (length != 1 + PIXELS * 4 || raw[0] != 0) {
            return null;
        }
        for (int i = 0; i < PIXELS; i++) {
            art[i] = getInt(raw, 1 + i * 4);
        }
        return art;
    }

    private static int putInt(byte[] out, int at, int value) {
        out[at] = (byte) (value >>> 24);
        out[at + 1] = (byte) (value >>> 16);
        out[at + 2] = (byte) (value >>> 8);
        out[at + 3] = (byte) value;
        return at + 4;
    }

    private static int getInt(byte[] in, int at) {
        return in[at] << 24 | (in[at + 1] & 255) << 16 | (in[at + 2] & 255) << 8 | in[at + 3] & 255;
    }

    private FlagArt() {}
}
