package me.danialisntcool.factionfriction.core.ui;

final class WarTableLook extends Look {
    private static final int WOOD = 0xFF3E2C1F;
    private static final int WOOD_DARK = 0xFF2A1D14;
    private static final int WOOD_LIGHT = 0xFF513A29;
    private static final int PAPER = 0xFFDCCDA8;
    private static final int PAPER_EDGE = 0xFFB9A67C;
    private static final int PAPER_DEEP = 0xFFCDBC93;
    private static final int INK = 0xFF2C2319;

    WarTableLook() {
        text = INK;
        muted = 0xFF6A5A42;
        heading = 0xFF17110B;
        focus = 0xFF8A3B22;
        accent = 0xFF7A3420;
        onAccent = 0xFFF4E9CF;
        good = 0xFF3F6330;
        bad = 0xFF92301C;
        line = 0xFFA8946A;
        track = 0xFFBFAE84;
        fieldText = INK;
        fieldHint = 0xFF75664C;
        sliderText = heading;
        tipText = 0xFFF1E6CB;
        tipMuted = 0xFFBFB08F;
    }

    @Override
    public Frame frame(int width, int height, int tabs) {
        Rect window = window(width, height, 500, 300);
        boolean labels = window.w() >= 400;
        int side = labels ? 84 : 26;
        Rect paper = window.inset(side, 8, 8, 8);
        return new Frame(window, paper.inset(12, 10, 12, 0).top(44), new Rect(window.x() + 4, paper.y() + 12, side - 2, paper.h() - 24),
            paper.inset(12, 62, 12, 10), new Rect(paper.right() - 45, paper.y() + 10, 33, 15), true, labels, false);
    }

    @Override
    public void backdrop(Ui ui, Frame frame, int faction) {
        dim(ui);
        Rect w = frame.window();
        ui.g.fill(w.x() - 2, w.y() - 2, w.w() + 4, w.h() + 4, 0xFF18100A);
        for (int y = 0, plank = 0; y < w.h(); y += 25, plank++) {
            int h = Math.min(25, w.h() - y);
            ui.g.gradient(w.x(), w.y() + y, w.w(), h, plank % 2 == 0 ? WOOD : 0xFF422F21, plank % 2 == 0 ? 0xFF38281C : WOOD);
            ui.g.fill(w.x(), w.y() + y, w.w(), 1, WOOD_LIGHT);
            ui.g.fill(w.x(), w.y() + y + h - 1, w.w(), 1, WOOD_DARK);
            int seam = w.x() + (plank * 137 + 90) % Math.max(1, w.w() - 20);
            ui.g.fill(seam, w.y() + y, 1, h, WOOD_DARK);
        }
        Rect head = frame.head();
        Rect paper = new Rect(head.x() - 12, head.y() - 10, head.w() + 24, w.h() - 16);
        ui.g.fill(paper.x() + 3, paper.y() + 3, paper.w(), paper.h(), 0x60000000);
        ui.g.fill(paper.x(), paper.y(), paper.w(), paper.h(), PAPER);
        outline(ui, paper, PAPER_EDGE);
        ui.g.fill(paper.x() + 1, paper.bottom() - 4, paper.w() - 2, 3, PAPER_DEEP);
        for (int fold = 1; fold < 3; fold++) {
            ui.g.fill(paper.x() + paper.w() * fold / 3, paper.y() + 1, 1, paper.h() - 2, 0x14000000);
        }
        for (int corner = 0; corner < 4; corner++) {
            int px = (corner & 1) == 0 ? paper.x() + 3 : paper.right() - 7;
            int py = corner < 2 ? paper.y() + 3 : paper.bottom() - 7;
            ui.g.fill(px, py, 4, 4, 0xFF8C6A2E);
            ui.g.fill(px, py, 3, 3, 0xFFD2A851);
        }
        stitch(ui, head.x(), head.bottom() + 3, head.w(), false, shade(faction, 0.8f));
    }

    @Override
    public Rect sheet(Ui ui, Rect area, int faction) {
        ui.g.fill(area.x() + 3, area.y() + 3, area.w(), area.h(), 0x70000000);
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), PAPER);
        outline(ui, area, PAPER_EDGE);
        stitch(ui, area.x() + 4, area.y() + 3, area.w() - 8, false, shade(faction, 0.8f));
        return area.inset(8, 9, 8, 8);
    }

    @Override
    public void tab(Ui ui, Rect area, String icon, String label, boolean active, boolean hot, int faction, Frame frame) {
        int reach = active ? 4 : hot ? 1 : 0;
        Rect ribbon = new Rect(area.x() + 4 - reach, area.y(), area.w() - 4 + reach, area.h());
        int cloth = active ? opaque(faction) : hot ? 0xFF6B4E37 : 0xFF5A4230;
        ui.g.fill(ribbon.x(), ribbon.y() + 1, ribbon.w(), ribbon.h(), 0x50000000);
        ui.g.fill(ribbon.x(), ribbon.y(), ribbon.w(), ribbon.h(), cloth);
        int ink = active ? readable(cloth) : 0xFFE7D8B8;
        stitch(ui, ribbon.x() + 3, ribbon.y() + 2, ribbon.w() - 5, false, active ? ink & 0x60FFFFFF : 0x30FFFFFF);
        stitch(ui, ribbon.x() + 3, ribbon.bottom() - 3, ribbon.w() - 5, false, active ? ink & 0x60FFFFFF : 0x30FFFFFF);
        Icons.draw(ui.g, icon, area.x() + 9, area.y() + (area.h() - 9) / 2, ink);
        if (frame.labels()) {
            ui.g.text(ui.fit(label, area.w() - 27), area.x() + 23, area.y() + (area.h() - 8) / 2, ink, false);
        }
    }

    @Override
    public void panel(Ui ui, Rect area) {
        box(ui, area, 0xFFD3C39B, line);
    }

    @Override
    public void button(Ui ui, Rect area, Ui.Tone tone, boolean enabled, boolean hot) {
        if (!enabled) {
            box(ui, area, 0xFFD0C098, 0xFFBBA97F);
            return;
        }
        int fill = switch (tone) {
            case PRIMARY -> hot ? 0xFF8E4028 : accent;
            case DANGER -> hot ? 0xFFA3402A : 0xFF8A2F1C;
            case QUIET -> hot ? 0xFFC6B386 : 0xFFD0BF95;
            case PLAIN -> hot ? 0xFF5F4733 : 0xFF4D3828;
        };
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), shade(fill, 0.6f));
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, area.h() - 3, fill);
        ui.g.fill(area.x() + 1, area.y() + 1, area.w() - 2, 1, shade(fill, 1.2f));
    }

    @Override
    public int buttonText(Ui.Tone tone, boolean enabled, boolean hot) {
        return !enabled ? 0xFF7D6E53 : tone == Ui.Tone.QUIET ? INK : 0xFFF4E9CF;
    }

    @Override
    public void field(Ui ui, Rect area, boolean focused, boolean enabled) {
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), enabled ? 0xFFEADFC1 : PAPER_DEEP);
        outline(ui, area, focused ? focus : line);
    }

    @Override
    public void row(Ui ui, Rect area, boolean hot, boolean selected) {
        if (selected || hot) {
            ui.g.fill(area.x(), area.y(), area.w(), area.h(), selected ? 0xFFC3B083 : 0xFFD0C097);
        }
        ui.g.fill(area.x(), area.bottom() - 1, area.w(), 1, 0x40A8946A);
    }
}
