package me.danialisntcool.factionfriction.core.ui;

import java.util.function.IntConsumer;

public final class ColorPicker {
    private static final int[] DYES = {0xF9FFFE, 0x9D9D97, 0x474F52, 0x1D1D21, 0x835432, 0xB02E26, 0xF9801D, 0xFED83D,
        0x80C71F, 0x5E7C16, 0x169C9C, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xC74EBD, 0xF38BAA};
    private static final int HUE_WIDTH = 10;

    private final Field hex = new Field(7, "", c -> c == '#' || Character.digit(c, 16) >= 0);
    private final String id;
    private float hue;
    private float saturation;
    private float value;
    private int shown = -1;

    public ColorPicker(String id) {
        this.id = id;
    }

    private void load(int color) {
        float r = (color >> 16 & 255) / 255f;
        float g = (color >> 8 & 255) / 255f;
        float b = (color & 255) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float span = max - Math.min(r, Math.min(g, b));
        value = max;
        saturation = max == 0 ? 0 : span / max;
        if (span > 0) {
            float raw = max == r ? (g - b) / span : max == g ? 2 + (b - r) / span : 4 + (r - g) / span;
            hue = (raw / 6 + 1) % 1;
        }
        shown = color;
        hex.set(String.format("%06X", color));
    }

    static int hsv(float hue, float saturation, float value) {
        float sector = (hue % 1) * 6;
        float part = sector - (float) Math.floor(sector);
        float p = value * (1 - saturation);
        float q = value * (1 - saturation * part);
        float t = value * (1 - saturation * (1 - part));
        return switch ((int) sector) {
            case 0 -> rgb(value, t, p);
            case 1 -> rgb(q, value, p);
            case 2 -> rgb(p, value, t);
            case 3 -> rgb(p, q, value);
            case 4 -> rgb(t, p, value);
            default -> rgb(value, p, q);
        };
    }

    private static int rgb(float r, float g, float b) {
        return Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }

    public int height(int width, int square) {
        return square + 4 + 16 + 4 + swatchRows(width) * 11;
    }

    private static int swatchRows(int width) {
        return (DYES.length + perRow(width) - 1) / perRow(width);
    }

    private static int perRow(int width) {
        return width >= 176 ? 16 : 8;
    }

    public int draw(Ui ui, Rect area, int color, int square) {
        if (color != shown) {
            load(color);
        }
        int result = color;
        Rect field = new Rect(area.x(), area.y(), area.w() - HUE_WIDTH - 4, square);
        for (int x = 0; x < field.w(); x += 2) {
            int top = 0xFF000000 | hsv(hue, x / (float) (field.w() - 1), 1);
            ui.g.gradient(field.x() + x, field.y(), Math.min(2, field.w() - x), field.h(), top, 0xFF000000);
        }
        ui.look.outline(ui, field.inset(-1), ui.look.line);
        Rect strip = new Rect(area.right() - HUE_WIDTH, area.y(), HUE_WIDTH, square);
        for (int i = 0; i < 6; i++) {
            int from = strip.h() * i / 6;
            int to = strip.h() * (i + 1) / 6;
            ui.g.gradient(strip.x(), strip.y() + from, strip.w(), to - from, 0xFF000000 | hsv(i / 6f, 1, 1), 0xFF000000 | hsv((i + 1) / 6f, 1, 1));
        }
        ui.look.outline(ui, strip.inset(-1), ui.look.line);
        if (ui.grab(id + ":field", field, 0)) {
            saturation = Math.max(0, Math.min(1, (ui.mouseX - field.x()) / (float) (field.w() - 1)));
            value = 1 - Math.max(0, Math.min(1, (ui.mouseY - field.y()) / (float) (field.h() - 1)));
            result = hsv(hue, saturation, value);
        }
        if (ui.grab(id + ":hue", strip, 0)) {
            hue = Math.max(0, Math.min(0.9999f, (ui.mouseY - strip.y()) / (float) strip.h()));
            result = hsv(hue, saturation, value);
        }
        int dotX = field.x() + Math.round(saturation * (field.w() - 1));
        int dotY = field.y() + Math.round((1 - value) * (field.h() - 1));
        ui.look.outline(ui, new Rect(dotX - 3, dotY - 3, 7, 7), 0xFF000000);
        ui.look.outline(ui, new Rect(dotX - 2, dotY - 2, 5, 5), 0xFFFFFFFF);
        int markY = strip.y() + Math.round(hue * (strip.h() - 1));
        ui.g.fill(strip.x() - 2, markY - 1, strip.w() + 4, 3, 0xFF000000);
        ui.g.fill(strip.x() - 1, markY, strip.w() + 2, 1, 0xFFFFFFFF);
        if (result != color) {
            shown = result;
            hex.set(String.format("%06X", result));
        }
        int y = area.y() + square + 4;
        ui.g.fill(area.x(), y, 16, 16, 0xFF000000 | result);
        ui.look.outline(ui, new Rect(area.x(), y, 16, 16), ui.look.line);
        if (ui.field(id + ":hex", new Rect(area.x() + 20, y, area.w() - 20, 16), hex, ui.t("color.hex"), true)) {
            String typed = hex.get().replace("#", "");
            if (typed.length() == 6) {
                String keep = hex.get();
                result = Integer.parseInt(typed, 16);
                load(result);
                hex.set(keep);
            }
        }
        y += 20;
        int columns = perRow(area.w());
        for (int i = 0; i < DYES.length; i++) {
            int x0 = area.x() + i % columns * area.w() / columns;
            int x1 = area.x() + (i % columns + 1) * area.w() / columns - 1;
            Rect swatch = new Rect(x0, y + i / columns * 11, x1 - x0, 10);
            ui.g.fill(swatch.x(), swatch.y(), swatch.w(), swatch.h(), 0xFF000000 | DYES[i]);
            if (ui.hover(swatch)) {
                ui.look.outline(ui, swatch, ui.look.heading);
            }
            if (ui.pressed(swatch, 0)) {
                result = DYES[i];
                ui.sound();
            }
        }
        return result;
    }

    public static void open(Ui ui, String title, int start, int faction, IntConsumer done) {
        var picker = new ColorPicker("pick");
        int[] color = {start};
        ui.open(u -> {
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(156, 176), faction);
            u.text(title, area.x(), area.y(), area.w(), u.look.heading);
            color[0] = picker.draw(u, area.below(14), color[0], 72);
            Rect actions = area.base(18);
            if (u.button("pick:cancel", actions.column(0, 2, 4), u.t("action.cancel"))) {
                u.dismiss();
            }
            if (u.button("pick:use", actions.column(1, 2, 4), u.t("action.use"), Ui.Tone.PRIMARY, true)) {
                u.dismiss();
                done.accept(color[0]);
            }
        });
    }
}
