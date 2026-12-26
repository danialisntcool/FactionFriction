package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.model.FlagArt;

public final class Look {
    public record Frame(Rect window, Rect crest, Rect nav, Rect foot, Rect title, Rect body, Rect close, int row, boolean labels) {
        public Rect entry(int index, int groupsBefore) {
            return new Rect(nav.x(), nav.y() + index * row + groupsBefore * GROUP, nav.w(), row);
        }
    }

    public static final Look STANDARD = new Look();
    public static final int HEADER = 16;
    public static final int GAP = 6;
    public static final int SEAM = 12;
    private static final int EDGE = 5;
    private static final int GROUP = 7;
    private static final int FOOT = 28;
    private static final int FOOT_NEEDS = 240;
    private static final int[] SEAM_X = {0, 7, 15, 24, 31, 40, 49, 57, 66, 74, 83, 92, 100, 113};
    private static final int[] SEAM_Y = {2, 6, 1, 7, 3, 8, 1, 5, 0, 6, 2, 7, 1, 5};

    private static final int WOOD = 0xFF4B3625;
    private static final int WOOD_LIGHT = 0xFF634932;
    private static final int WOOD_DARK = 0xFF2B1E14;
    private static final int LEATHER = 0xFF3B2521;
    private static final int LEATHER_DARK = 0xFF2C1A17;
    private static final int LEATHER_LIGHT = 0xFF503430;
    private static final int PAGE = 0xFFE4D8BA;
    private static final int PANEL = 0xFFF1E9D5;
    private static final int STRIP = 0xFFD5C59F;
    private static final int BRASS = 0xFFC79A48;
    private static final int GOLD = 0xFFE8B34C;
    private static final int GOLD_LIGHT = 0xFFFFF2CF;

    public final int text = 0xFF2B231A;
    public final int muted = 0xFF6A5B44;
    public final int heading = 0xFF1B140D;
    public final int focus = 0xFF2F4A6B;
    public final int accent = 0xFF2F4A6B;
    public final int onAccent = 0xFFF5EEDD;
    public final int good = 0xFF3A6330;
    public final int bad = 0xFF93301C;
    public final int line = 0xFFB9A67E;
    public final int track = 0xFFD3C5A2;
    public final int fieldText = 0xFF2B231A;
    public final int fieldHint = 0xFF776850;
    public final int tipText = 0xFFF3EAD5;
    public final int tipMuted = 0xFFC4B595;
    public final int cream = 0xFFEFE3C8;
    public final int creamMuted = 0xFFD2C2A4;
    public final int gold = GOLD;

    private Look() {}

    public Frame frame(int width, int height, int tabs, int groups, int tallestCrest) {
        int w = Math.min(580, width - 12);
        int h = Math.min(336, height - 12);
        Rect window = new Rect((width - w) / 2, (height - h) / 2, w, h);
        Rect inner = window.inset(EDGE);
        boolean labels = w >= 400;
        Rect side = inner.left(labels ? 112 : 28);
        Rect page = inner.after(side.w());
        int footed = labels && side.h() >= FOOT_NEEDS ? FOOT : 0;
        int breaks = (groups - 1) * GROUP;
        int row = Math.max(13, Math.min(19, (side.h() - footed - (labels ? 80 : 42) - breaks - 6) / tabs));
        int list = row * tabs + breaks;
        Rect crest = side.top(Math.min(labels ? tallestCrest : 42, side.h() - footed - list - 6));
        Rect nav = new Rect(side.x(), crest.bottom() + 3, side.w(), list);
        Rect foot = new Rect(side.x(), side.bottom() - footed, side.w(), footed);
        Rect title = page.inset(10, 0, 8, 0).top(26);
        return new Frame(window, crest, nav, foot, title, page.inset(8, 32, 8, 8), new Rect(page.right() - 23, page.y() + 6, 15, 15), row, labels);
    }

    public void dim(Ui ui) {
        ui.g.fill(0, 0, ui.width, ui.height, ui.prefs.dim.get() * 255 / 100 << 24 | 0x0B0A09);
    }

    private void wood(Ui ui, Rect area) {
        ui.g.fill(area.x() - 2, area.y() - 2, area.w() + 4, area.h() + 4, 0xFF150D08);
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), WOOD);
        ui.g.fill(area.x(), area.y(), area.w(), 1, WOOD_LIGHT);
        ui.g.fill(area.x(), area.y(), 1, area.h(), WOOD_LIGHT);
        ui.g.fill(area.x(), area.bottom() - 1, area.w(), 1, WOOD_DARK);
        ui.g.fill(area.right() - 1, area.y(), 1, area.h(), WOOD_DARK);
    }

    private void bracket(Ui ui, Rect area) {
        for (int corner = 0; corner < 4; corner++) {
            boolean left = (corner & 1) == 0;
            boolean top = corner < 2;
            int x = left ? area.x() : area.right() - 12;
            int y = top ? area.y() : area.bottom() - 4;
            ui.g.fill(x, y, 12, 4, BRASS);
            ui.g.fill(left ? area.x() : area.right() - 4, top ? area.y() : area.bottom() - 12, 4, 12, BRASS);
            ui.g.fill(left ? area.x() + 1 : area.right() - 3, top ? area.y() + 1 : area.bottom() - 3, 2, 2, 0xFF6E4F1D);
        }
    }

    public void backdrop(Ui ui, Frame frame, int faction) {
        dim(ui);
        Rect window = frame.window();
        wood(ui, window);
        Rect inner = window.inset(EDGE);
        Rect side = new Rect(inner.x(), inner.y(), frame.crest().w(), inner.h());
        Rect page = inner.after(side.w());
        ui.g.fill(inner.x() - 1, inner.y() - 1, inner.w() + 2, inner.h() + 2, WOOD_DARK);
        ui.g.fill(side.x(), side.y(), side.w(), side.h(), LEATHER);
        ui.g.fill(page.x(), page.y(), page.w(), page.h(), PAGE);
        cloth(ui, frame.crest(), faction);
        if (frame.foot().h() > 0) {
            ui.g.fill(frame.foot().x(), frame.foot().y(), frame.foot().w(), frame.foot().h(), LEATHER_DARK);
            ui.g.fill(frame.foot().x(), frame.foot().y(), frame.foot().w(), 1, LEATHER_LIGHT);
        }
        for (int i = 0; i < 4; i++) {
            ui.g.fill(page.x() + i, page.y(), 1, page.h(), (4 - i) * 14 << 24);
        }
        ui.g.fill(page.x(), page.y(), page.w(), 26, STRIP);
        ui.g.fill(page.x(), page.y() + 26, page.w(), 1, line);
        ui.g.fill(page.x(), page.y() + 27, page.w(), 2, opaque(faction));
        bracket(ui, window);
    }

    private void cloth(Ui ui, Rect crest, int faction) {
        int base = shade(faction, 0.52f);
        for (int i = 0; i < crest.w(); i++) {
            int x = crest.x() + i;
            int seam = crest.bottom() - SEAM + seam(i);
            ui.g.fill(x, crest.y(), 1, seam - crest.y(), shade(base, 1 + 0.09f * (float) Math.sin(i / 5.5)));
            ui.g.fill(x, seam, 1, 1, GOLD);
            ui.g.fill(x, seam + 1, 1, 1, GOLD_LIGHT);
            ui.g.fill(x, seam + 2, 1, 1, GOLD);
            ui.g.fill(x, seam + 3, 1, 1, LEATHER_DARK);
        }
    }

    private static int seam(int at) {
        int knot = 1;
        while (knot < SEAM_X.length - 1 && SEAM_X[knot] < at) {
            knot++;
        }
        int from = SEAM_X[knot - 1];
        return Math.round(SEAM_Y[knot - 1] + (SEAM_Y[knot] - SEAM_Y[knot - 1]) * (at - from) / (float) (SEAM_X[knot] - from));
    }

    public Rect plate(Ui ui, Rect area) {
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), WOOD_DARK);
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, area.h() - 2, 0xFF6E4A2E);
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, 1, 0xFF8A6140);
        ui.g.fill(area.x() + 3, area.y() + 3, area.w() - 6, area.h() - 6, WOOD_DARK);
        return area.inset(4);
    }

    public void groove(Ui ui, Rect above) {
        int y = above.bottom() + GROUP / 2 - 1;
        ui.g.fill(above.x() + 9, y, above.w() - 18, 1, LEATHER_DARK);
        ui.g.fill(above.x() + 9, y + 1, above.w() - 18, 1, LEATHER_LIGHT);
    }

    public Rect sheet(Ui ui, Rect area, int faction) {
        paper(ui, area, 18, faction, PANEL);
        return area.inset(11, 8, 11, 11);
    }

    public Rect desk(Ui ui, Rect area, int faction) {
        paper(ui, area, 26, faction, PAGE);
        return area.inset(9, 7, 9, 9);
    }

    private void paper(Ui ui, Rect area, int header, int faction, int fill) {
        wood(ui, area);
        Rect inner = area.inset(3);
        ui.g.fill(inner.x(), inner.y(), inner.w(), inner.h(), fill);
        ui.g.fill(inner.x(), inner.y(), inner.w(), header, STRIP);
        ui.g.fill(inner.x(), inner.y() + header, inner.w(), 1, opaque(faction));
    }

    public Rect section(Ui ui, Rect area, String title, String detail) {
        box(ui, area, PANEL, line);
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, HEADER - 1, STRIP);
        ui.g.fill(area.x() + 1, area.y() + HEADER, area.w() - 2, 1, line);
        int room = area.w() - 14;
        if (!detail.isEmpty()) {
            int width = Math.min(ui.g.textWidth(detail), room / 2);
            ui.textEnd(ui.fit(detail, width), area.right() - 7, area.y() + 5, muted);
            room -= width + 8;
        }
        ui.text(title, area.x() + 7, area.y() + 5, room, heading);
        return area.inset(7, HEADER + 6, 7, 6);
    }

    public Rect bar(Ui ui, Rect section, int height) {
        Rect bar = new Rect(section.x() + 1, section.bottom() - height, section.w() - 2, height - 1);
        ui.g.fill(bar.x(), bar.y(), bar.w(), bar.h(), 0xFFE2D5B5);
        ui.g.fill(bar.x(), bar.y() - 1, bar.w(), 1, line);
        return bar.inset(6, 4, 6, 3);
    }

    public void columns(Ui ui, Rect area) {
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), 0xFFE7DBBE);
        ui.g.fill(area.x(), area.bottom() - 1, area.w(), 1, line);
    }

    public void tab(Ui ui, Rect area, String icon, String label, boolean active, boolean hot, int badge, int faction, boolean labels) {
        int ink = active ? heading : hot ? cream : 0xFFDCCCAA;
        if (active) {
            ui.g.fill(area.x(), area.y(), area.w() + 4, area.h(), PAGE);
            ui.g.fill(area.x(), area.y(), 4, area.h(), opaque(faction));
            ui.g.fill(area.x(), area.y() - 1, area.w(), 1, LEATHER_DARK);
            ui.g.fill(area.x(), area.bottom(), area.w(), 1, LEATHER_DARK);
        } else if (hot) {
            ui.g.fill(area.x(), area.y(), area.w(), area.h(), LEATHER_LIGHT);
        }
        int middle = area.y() + (area.h() - 8) / 2;
        Icons.draw(ui.g, icon, area.x() + (labels ? 11 : (area.w() - Icons.SIZE) / 2 + 1), middle, ink);
        String count = badge > 99 ? "99+" : Integer.toString(badge);
        int width = badge > 0 ? ui.g.textWidth(count) + 6 : 0;
        if (labels) {
            ui.text(label, area.x() + 27, middle, area.w() - 33 - width, ink);
        }
        if (badge > 0) {
            Rect mark = labels ? new Rect(area.right() - width - 5, area.y() + (area.h() - 11) / 2, width, 11)
                : new Rect(area.right() - 7, area.y() + 1, 5, 5);
            ui.g.fill(mark.x(), mark.y(), mark.w(), mark.h(), 0xFFA5371F);
            if (labels) {
                ui.text(count, mark.x() + 3, mark.y() + 2, 0xFFFFF4DF);
            }
        }
    }

    public void panel(Ui ui, Rect area) {
        box(ui, area, PANEL, line);
    }

    public void button(Ui ui, Rect area, Ui.Tone tone, boolean enabled, boolean hot) {
        if (!enabled) {
            box(ui, area, 0xFFE0D3B2, 0xFFC6B58E);
            return;
        }
        int fill = switch (tone) {
            case PRIMARY -> hot ? 0xFF3D5E87 : accent;
            case DANGER -> hot ? 0xFFA8432C : 0xFF8C311D;
            case QUIET -> hot ? 0xFFFAF4E6 : 0xFFE9DEC3;
            case PLAIN -> hot ? 0xFF6A4F38 : 0xFF553E2B;
        };
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), tone == Ui.Tone.QUIET ? line : shade(fill, 0.55f));
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, area.h() - 3, fill);
        ui.g.fill(area.x() + 1, area.bottom() - 2, area.w() - 2, 1, shade(fill, 0.8f));
        if (tone != Ui.Tone.QUIET) {
            ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, 1, shade(fill, 1.25f));
        }
    }

    public int buttonText(Ui.Tone tone, boolean enabled, boolean hot) {
        return !enabled ? 0xFF8A7B60 : tone == Ui.Tone.QUIET ? text : onAccent;
    }

    public void field(Ui ui, Rect area, boolean focused, boolean enabled) {
        box(ui, area, enabled ? 0xFFFBF7EC : 0xFFE6DBC0, focused ? focus : line);
        if (focused) {
            outline(ui, area.inset(-1), 0x602F4A6B);
        }
    }

    public void row(Ui ui, Rect area, boolean hot, boolean selected) {
        if (selected || hot) {
            ui.g.fill(area.x(), area.y(), area.w(), area.h() - 1, selected ? 0xFFDCCDA6 : 0xFFE9DFC5);
        }
        ui.g.fill(area.x(), area.bottom() - 1, area.w(), 1, 0xFFDDD0AF);
    }

    public void outline(Ui ui, Rect area, int color) {
        ui.g.fill(area.x(), area.y(), area.w(), 1, color);
        ui.g.fill(area.x(), area.bottom() - 1, area.w(), 1, color);
        ui.g.fill(area.x(), area.y() + 1, 1, area.h() - 2, color);
        ui.g.fill(area.right() - 1, area.y() + 1, 1, area.h() - 2, color);
    }

    private void box(Ui ui, Rect area, int fill, int border) {
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, area.h() - 2, fill);
        outline(ui, area, border);
    }

    public void checkbox(Ui ui, Rect area, boolean on, boolean enabled, boolean hot) {
        box(ui, area, on ? enabled ? accent : muted : 0xFFFBF7EC, hot ? heading : on ? shade(accent, 0.7f) : line);
    }

    public void slider(Ui ui, Rect area, double at, boolean hot) {
        box(ui, area, 0xFFFBF7EC, line);
        int x = area.x() + 1 + (int) Math.round((area.w() - 7) * at);
        ui.g.fill(area.x() + 1, area.y() + 1, x - area.x(), area.h() - 2, (accent & 0xFFFFFF) | 0x38000000);
        ui.g.fill(x, area.y() + 1, 5, area.h() - 2, hot ? heading : accent);
    }

    public void scrollbar(Ui ui, Rect rail, Rect thumb) {
        ui.g.fill(rail.x(), rail.y(), rail.w(), rail.h(), 0xFFE2D5B5);
        ui.g.fill(thumb.x() + 1, thumb.y(), thumb.w() - 1, thumb.h(), 0xFF9A875F);
    }

    public void tooltip(Ui ui, Rect area) {
        box(ui, area, 0xF5231913, BRASS);
    }

    public int chip(Ui ui, String label, int right, int y, int color) {
        int width = ui.g.textWidth(label) + 8;
        box(ui, new Rect(right - width, y, width, 11), (color & 0xFFFFFF) | 0x24000000, color);
        ui.text(label, right - width + 4, y + 2, color);
        return right - width;
    }

    public void seal(Ui ui, int x, int y, int color) {
        int wax = opaque(color);
        ui.g.fill(x + 2, y, 8, 12, wax);
        ui.g.fill(x, y + 2, 12, 8, wax);
        ui.g.fill(x + 1, y + 1, 10, 10, wax);
        ui.g.fill(x + 2, y + 1, 6, 1, shade(color, 1.35f));
        ui.g.fill(x + 1, y + 2, 1, 5, shade(color, 1.35f));
        ui.g.fill(x + 3, y + 10, 7, 1, shade(color, 0.65f));
        ui.g.fill(x + 10, y + 4, 1, 6, shade(color, 0.65f));
    }

    public static int opaque(int color) {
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

    private static int shade(int color, float factor) {
        return FlagArt.shade(opaque(color), factor);
    }
}
