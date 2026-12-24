package me.danialisntcool.factionfriction.core.ui;

final class ClassicLook extends Look {
    private static final int GREY = 0xFFC6C6C6;
    private static final int LIGHT = 0xFFFFFFFF;
    private static final int DARK = 0xFF555555;
    private static final int SLOT = 0xFF8B8B8B;

    ClassicLook() {
        text = 0xFF303030;
        muted = 0xFF555555;
        heading = 0xFF1C1C1C;
        focus = 0xFF1C1C1C;
        accent = 0xFF3F6B2E;
        onAccent = 0xFFFFFFFF;
        good = 0xFF2C5A1E;
        bad = 0xFF8C1F1F;
        line = 0xFF8B8B8B;
        track = 0xFF9A9A9A;
        fieldText = 0xFFF0F0F0;
        fieldHint = 0xFFA0A0A0;
        sliderText = 0xFFFFFFFF;
        tipText = 0xFFFFFFFF;
        tipMuted = 0xFFB8B8B8;
    }

    @Override
    public Frame frame(int width, int height, int tabs) {
        Rect whole = window(width, height, 440, 290);
        Rect window = whole.inset(0, 24, 0, 0);
        return new Frame(window, window.inset(10, 9, 10, 0).top(36), new Rect(whole.x() + 4, whole.y(), Math.min(whole.w() - 8, tabs * 30), 27),
            window.inset(10, 51, 10, 10), new Rect(window.right() - 43, window.y() + 9, 33, 15), false, false, false);
    }

    private void bevel(Ui ui, Rect area, int fill, int high, int low) {
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), low);
        ui.g.fill(area.x(), area.y(), area.w() - 1, area.h() - 1, high);
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, area.h() - 2, fill);
    }

    @Override
    public void backdrop(Ui ui, Frame frame, int faction) {
        dim(ui);
        Rect w = frame.window();
        ui.g.fill(w.x() + 1, w.y() - 1, w.w() - 2, w.h() + 2, 0xFF000000);
        ui.g.fill(w.x() - 1, w.y() + 1, w.w() + 2, w.h() - 2, 0xFF000000);
        ui.g.fill(w.x(), w.y(), w.w(), w.h(), GREY);
        ui.g.fill(w.x(), w.y(), w.w() - 1, 2, LIGHT);
        ui.g.fill(w.x(), w.y(), 2, w.h() - 1, LIGHT);
        ui.g.fill(w.x() + 1, w.bottom() - 2, w.w() - 1, 2, DARK);
        ui.g.fill(w.right() - 2, w.y() + 1, 2, w.h() - 1, DARK);
        ui.g.fill(frame.head().x(), frame.head().bottom() + 2, frame.head().w(), 1, SLOT);
        ui.g.fill(frame.head().x(), frame.head().bottom() + 3, frame.head().w(), 1, LIGHT);
    }

    @Override
    public Rect sheet(Ui ui, Rect area, int faction) {
        ui.g.fill(area.x() - 1, area.y() - 1, area.w() + 2, area.h() + 2, 0xFF000000);
        bevel(ui, area, GREY, LIGHT, DARK);
        ui.g.fill(area.x() + 3, area.y() + 3, area.w() - 6, 2, opaque(faction));
        return area.inset(8, 9, 8, 8);
    }

    @Override
    public void tab(Ui ui, Rect area, String icon, String label, boolean active, boolean hot, int faction, Frame frame) {
        int drop = active ? 0 : 2;
        Rect tab = new Rect(area.x(), area.y() + drop, area.w(), area.h() - drop - (active ? 0 : 3));
        ui.g.fill(tab.x() + 1, tab.y() - 1, tab.w() - 2, 1, 0xFF000000);
        ui.g.fill(tab.x() - 1, tab.y() + 1, tab.w() + 2, tab.h() - (active ? 3 : 1), 0xFF000000);
        ui.g.fill(tab.x(), tab.y(), tab.w(), tab.h(), active ? GREY : hot ? 0xFFA8A8A8 : 0xFF9A9A9A);
        ui.g.fill(tab.x(), tab.y(), tab.w() - 1, 1, LIGHT);
        ui.g.fill(tab.x(), tab.y(), 1, tab.h() - 1, LIGHT);
        if (active) {
            ui.g.fill(tab.x() + 3, tab.y() + 2, tab.w() - 6, 2, opaque(faction));
        }
        Icons.draw(ui.g, icon, area.x() + (area.w() - 9) / 2, area.y() + 9, active ? heading : 0xFF3A3A3A);
        ui.tip(area, label);
    }

    @Override
    public void panel(Ui ui, Rect area) {
        bevel(ui, area, 0xFFB5B5B5, 0xFF6B6B6B, LIGHT);
    }

    @Override
    public void button(Ui ui, Rect area, Ui.Tone tone, boolean enabled, boolean hot) {
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), hot && enabled ? LIGHT : 0xFF000000);
        int fill = !enabled ? 0xFF4A4A4A : switch (tone) {
            case PRIMARY -> 0xFF4F7F3B;
            case DANGER -> 0xFF8A3A3A;
            case QUIET -> 0xFF7A7A7A;
            case PLAIN -> 0xFF6A6A6A;
        };
        Rect inner = area.inset(1);
        ui.g.fill(inner.x(), inner.y(), inner.w(), inner.h(), fill);
        if (enabled) {
            ui.g.fill(inner.x(), inner.y(), inner.w(), 1, shade(fill, 1.35f));
            ui.g.fill(inner.x(), inner.bottom() - 2, inner.w(), 2, shade(fill, 0.7f));
        }
    }

    @Override
    public int buttonText(Ui.Tone tone, boolean enabled, boolean hot) {
        return !enabled ? 0xFFA0A0A0 : hot ? 0xFFFFFFA0 : 0xFFFFFFFF;
    }

    @Override
    public void field(Ui ui, Rect area, boolean focused, boolean enabled) {
        box(ui, area, enabled ? 0xFF000000 : 0xFF3A3A3A, focused ? LIGHT : 0xFFA0A0A0);
    }

    @Override
    public void row(Ui ui, Rect area, boolean hot, boolean selected) {
        bevel(ui, area.inset(0, 0, 0, 1), selected ? 0xFFDDE3C6 : hot ? 0xFFD6D6D6 : 0xFFBDBDBD, 0xFF8B8B8B, 0xFFE8E8E8);
    }

    @Override
    public void checkbox(Ui ui, Rect area, boolean on, boolean enabled, boolean hot) {
        box(ui, area, on ? enabled ? accent : SLOT : 0xFF000000, hot ? LIGHT : 0xFFA0A0A0);
    }

    @Override
    public void slider(Ui ui, Rect area, double at, boolean hot) {
        box(ui, area, 0xFF3C3C3C, 0xFF000000);
        int x = area.x() + 1 + (int) Math.round((area.w() - 9) * at);
        button(ui, new Rect(x, area.y(), 7, area.h()), Ui.Tone.PLAIN, true, hot);
    }
}
