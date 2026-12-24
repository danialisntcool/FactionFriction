package me.danialisntcool.factionfriction.core.ui;

final class LedgerLook extends Look {
    private static final int LEATHER = 0xFF4A2530;
    private static final int PAGE = 0xFFEDE6D6;
    private static final int PAGE_SHADE = 0xFFDDD4C0;
    private static final int INK = 0xFF26242B;

    LedgerLook() {
        text = INK;
        muted = 0xFF67606A;
        heading = 0xFF1A181F;
        focus = 0xFF2F5178;
        accent = 0xFF2F4A6B;
        onAccent = 0xFFF3EEE2;
        good = 0xFF35663F;
        bad = 0xFF9A2F31;
        line = 0xFFC4B9A2;
        track = 0xFFD6CCB7;
        fieldText = INK;
        fieldHint = 0xFF746D74;
        sliderText = heading;
        tipText = 0xFFF3EEE2;
        tipMuted = 0xFFBDB5A6;
    }

    @Override
    public Frame frame(int width, int height, int tabs) {
        Rect window = window(width, height, 520, 304);
        int left = window.w() >= 400 ? 148 : 112;
        Rect page = new Rect(window.x() + 8, window.y() + 7, left, window.h() - 14);
        int headHeight = window.h() >= 280 ? 104 : window.h() >= 240 ? 88 : 74;
        return new Frame(window, page.inset(10, 10, 12, 0).top(headHeight), page.inset(10, 16 + headHeight, 12, 8),
            new Rect(window.x() + 8 + left + 16, window.y() + 16, window.w() - left - 42, window.h() - 34),
            new Rect(window.right() - 51, window.y() + 12, 33, 15), true, true, true);
    }

    @Override
    public Rect tabArea(Ui ui, Frame frame, java.util.List<String> labels, int index) {
        return frame.nav().row(index, Math.min(17, frame.nav().h() / labels.size()), 0);
    }

    @Override
    public void backdrop(Ui ui, Frame frame, int faction) {
        dim(ui);
        Rect w = frame.window();
        ui.g.fill(w.x() - 1, w.y() - 1, w.w() + 2, w.h() + 2, 0xFF1D0E13);
        ui.g.fill(w.x(), w.y(), w.w(), w.h(), LEATHER);
        stitch(ui, w.x() + 3, w.y() + 3, w.w() - 6, false, 0xFF8A5A62);
        stitch(ui, w.x() + 3, w.bottom() - 4, w.w() - 6, false, 0xFF8A5A62);
        int spine = frame.head().right() + 12;
        Rect left = new Rect(w.x() + 8, w.y() + 7, spine - w.x() - 8, w.h() - 14);
        Rect right = new Rect(spine, w.y() + 7, w.right() - 8 - spine, w.h() - 14);
        ui.g.fill(left.x() + 2, left.bottom(), w.w() - 20, 2, 0xFFB9AF9A);
        ui.g.fill(left.x(), left.y(), left.w(), left.h(), PAGE);
        ui.g.fill(right.x(), right.y(), right.w(), right.h(), PAGE);
        for (int i = 0; i < 6; i++) {
            int alpha = (6 - i) * 7 << 24;
            ui.g.fill(spine - 1 - i, left.y(), 1, left.h(), alpha);
            ui.g.fill(spine + i, right.y(), 1, right.h(), alpha);
        }
        ui.g.fill(right.x() + 9, right.y(), 1, right.h(), 0x50B4474A);
        for (int y = right.y() + 21; y < right.bottom() - 4; y += 12) {
            ui.g.fill(right.x() + 10, y, right.w() - 12, 1, 0x0E2F4A6B);
        }
        int ribbon = left.right() - 24;
        ui.g.fill(ribbon, left.bottom() - 2, 8, 12, opaque(faction));
        ui.g.fill(ribbon + 3, left.bottom() + 8, 2, 2, LEATHER);
    }

    @Override
    public Rect sheet(Ui ui, Rect area, int faction) {
        ui.g.fill(area.x() + 2, area.y() + 2, area.w(), area.h(), 0x70000000);
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), PAGE);
        outline(ui, area, 0xFFB9AF9A);
        ui.g.fill(area.right() - 46, area.y() - 2, 8, 9, opaque(faction));
        return area.inset(8, 9, 8, 8);
    }

    @Override
    public void tab(Ui ui, Rect area, String icon, String label, boolean active, boolean hot, int faction, Frame frame) {
        int ink = active ? heading : hot ? accent : muted;
        int y = area.y() + (area.h() - 8) / 2;
        if (active) {
            ui.g.fill(area.x() - 5, y - 1, 3, 9, opaque(faction));
        }
        String shown = ui.fit(label, area.w() - 26);
        Icons.draw(ui.g, icon, area.x(), y, ink);
        ui.g.text(shown, area.x() + 14, y, ink, false);
        for (int x = area.x() + 18 + ui.g.textWidth(shown); x < area.right() - 8; x += 4) {
            ui.g.fill(x, y + 6, 1, 1, active ? heading : 0xFFAFA592);
        }
    }

    @Override
    public void panel(Ui ui, Rect area) {
        box(ui, area, 0xFFE5DDCA, line);
    }

    @Override
    public void button(Ui ui, Rect area, Ui.Tone tone, boolean enabled, boolean hot) {
        if (!enabled) {
            box(ui, area, PAGE_SHADE, line);
            return;
        }
        switch (tone) {
            case PRIMARY -> box(ui, area, hot ? 0xFF3B5B82 : accent, 0xFF1E324A);
            case DANGER -> box(ui, area, hot ? bad : PAGE, bad);
            case QUIET -> box(ui, area, hot ? PAGE_SHADE : 0xFFE8E0CF, line);
            case PLAIN -> box(ui, area, hot ? PAGE_SHADE : PAGE, 0xFF6F6872);
        }
    }

    @Override
    public int buttonText(Ui.Tone tone, boolean enabled, boolean hot) {
        return !enabled ? 0xFF817A7E : tone == Ui.Tone.PRIMARY ? onAccent : tone == Ui.Tone.DANGER ? hot ? onAccent : bad : INK;
    }

    @Override
    public void field(Ui ui, Rect area, boolean focused, boolean enabled) {
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), enabled ? 0xFFF5F0E4 : PAGE_SHADE);
        ui.g.fill(area.x(), area.bottom() - 1, area.w(), 1, focused ? focus : 0xFF6F6872);
        if (focused) {
            outline(ui, area, focus);
        }
    }

    @Override
    public void row(Ui ui, Rect area, boolean hot, boolean selected) {
        if (hot || selected) {
            ui.g.fill(area.x(), area.y(), area.w(), area.h(), selected ? 0xFFD3CBBA : PAGE_SHADE);
        }
        ui.g.fill(area.x(), area.bottom() - 1, area.w(), 1, line);
    }
}
