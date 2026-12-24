package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.model.FlagArt;

public abstract class Look {
    public record Frame(Rect window, Rect head, Rect nav, Rect body, Rect corner, boolean stacked, boolean labels, boolean tallHead) {}

    public int text;
    public int muted;
    public int heading;
    public int focus;
    public int accent;
    public int onAccent;
    public int good;
    public int bad;
    public int line;
    public int track;
    public int fieldText;
    public int fieldHint;
    public int sliderText;
    public int tipText;
    public int tipMuted;
    public boolean shadow;

    private static final Look[] ALL = {new WarTableLook(), new CommandLook(), new LedgerLook(), new ClassicLook()};

    public static Look of(Prefs.Look choice) {
        return ALL[choice.ordinal()];
    }

    public abstract Frame frame(int width, int height, int tabs);

    public abstract void backdrop(Ui ui, Frame frame, int faction);

    public abstract Rect sheet(Ui ui, Rect area, int faction);

    public abstract void tab(Ui ui, Rect area, String icon, String label, boolean active, boolean hot, int faction, Frame frame);

    public abstract void panel(Ui ui, Rect area);

    public abstract void button(Ui ui, Rect area, Ui.Tone tone, boolean enabled, boolean hot);

    public abstract int buttonText(Ui.Tone tone, boolean enabled, boolean hot);

    public abstract void field(Ui ui, Rect area, boolean focused, boolean enabled);

    public abstract void row(Ui ui, Rect area, boolean hot, boolean selected);

    public Rect tabArea(Ui ui, Frame frame, java.util.List<String> labels, int index) {
        int count = labels.size();
        return frame.stacked ? frame.nav.row(index, Math.min(22, (frame.nav.h() - (count - 1) * 2) / count), 2)
            : frame.nav.column(index, count, 2);
    }

    public void outline(Ui ui, Rect area, int color) {
        ui.g.fill(area.x(), area.y(), area.w(), 1, color);
        ui.g.fill(area.x(), area.bottom() - 1, area.w(), 1, color);
        ui.g.fill(area.x(), area.y() + 1, 1, area.h() - 2, color);
        ui.g.fill(area.right() - 1, area.y() + 1, 1, area.h() - 2, color);
    }

    protected void box(Ui ui, Rect area, int fill, int border) {
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, area.h() - 2, fill);
        outline(ui, area, border);
    }

    public void checkbox(Ui ui, Rect area, boolean on, boolean enabled, boolean hot) {
        box(ui, area, on ? enabled ? accent : track : track, hot ? heading : line);
    }

    public void slider(Ui ui, Rect area, double at, boolean hot) {
        box(ui, area, track, line);
        int x = area.x() + 1 + (int) Math.round((area.w() - 7) * at);
        ui.g.fill(area.x() + 1, area.y() + 1, x - area.x(), area.h() - 2, (accent & 0xFFFFFF) | 0x50000000);
        ui.g.fill(x, area.y() + 1, 5, area.h() - 2, hot ? heading : accent);
    }

    public void scrollbar(Ui ui, Rect rail, Rect thumb) {
        ui.g.fill(rail.x() + 1, rail.y(), 2, rail.h(), track);
        ui.g.fill(thumb.x(), thumb.y(), thumb.w(), thumb.h(), muted);
    }

    public void tooltip(Ui ui, Rect area) {
        box(ui, area, 0xF01A1714, 0xFF4B4239);
    }

    public void rule(Ui ui, int x, int y, int width) {
        ui.g.fill(x, y, width, 1, line);
    }

    protected void stitch(Ui ui, int x, int y, int length, boolean vertical, int color) {
        for (int i = 0; i < length; i += 5) {
            int dash = Math.min(3, length - i);
            ui.g.fill(vertical ? x : x + i, vertical ? y + i : y, vertical ? 1 : dash, vertical ? dash : 1, color);
        }
    }

    protected static int opaque(int color) {
        return 0xFF000000 | color;
    }

    public static int readable(int background) {
        double r = channel(background >> 16 & 255);
        double g = channel(background >> 8 & 255);
        double b = channel(background & 255);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b > 0.32 ? 0xFF1B1814 : 0xFFF6F0E2;
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    protected static int shade(int color, float factor) {
        return FlagArt.shade(opaque(color), factor);
    }

    protected void dim(Ui ui) {
        ui.g.fill(0, 0, ui.width, ui.height, ui.prefs.dim.get() * 255 / 100 << 24 | 0x0B0A09);
    }

    protected static Rect window(int width, int height, int maxWidth, int maxHeight) {
        int w = Math.min(maxWidth, width - 16);
        int h = Math.min(maxHeight, height - 16);
        return new Rect((width - w) / 2, (height - h) / 2, w, h);
    }
}
