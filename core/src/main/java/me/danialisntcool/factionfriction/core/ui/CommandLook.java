package me.danialisntcool.factionfriction.core.ui;

final class CommandLook extends Look {
    private static final int BASE = 0xF214171A;
    private static final int RAISED = 0xFF1D2125;
    private static final int RAISED_HOT = 0xFF292E33;

    CommandLook() {
        text = 0xFFD5D8D9;
        muted = 0xFF939A9E;
        heading = 0xFFF4F5F4;
        focus = 0xFFE5C07B;
        accent = 0xFFD9B36A;
        onAccent = 0xFF17140D;
        good = 0xFF8FBF86;
        bad = 0xFFDB8370;
        line = 0xFF353B40;
        track = 0xFF0E1012;
        fieldText = 0xFFF0F1F0;
        fieldHint = 0xFF8A9195;
        sliderText = 0xFFF4F5F4;
        tipText = 0xFFF4F5F4;
        tipMuted = 0xFFA5ABAE;
    }

    @Override
    public Frame frame(int width, int height, int tabs) {
        Rect window = new Rect(0, 0, width, height);
        boolean labels = width >= 460;
        int side = width >= 400 ? 128 : 96;
        return new Frame(window, new Rect(0, 26, side, height - 26).inset(12, 12, 12, 12), new Rect(0, 0, width, 25).inset(8, 0, 50, 0),
            new Rect(side + 12, 38, width - side - 24, height - 50), new Rect(width - 41, 5, 33, 15), false, labels, true);
    }

    @Override
    public void backdrop(Ui ui, Frame frame, int faction) {
        ui.g.fill(0, 0, ui.width, ui.height, BASE);
        ui.g.fill(0, 0, ui.width, 25, 0xFF0D0F11);
        ui.g.fill(0, 25, ui.width, 1, line);
        int side = frame.body().x() - 12;
        ui.g.fill(0, 26, side, ui.height - 26, 0xFF181B1E);
        ui.g.fill(side, 26, 1, ui.height - 26, line);
        for (int y = 38; y < ui.height; y += 24) {
            ui.g.fill(side - 3, y, 3, 1, line);
        }
        for (int x = side + 12; x < ui.width; x += 24) {
            ui.g.fill(x, 26, 1, 3, line);
        }
    }

    @Override
    public Rect sheet(Ui ui, Rect area, int faction) {
        box(ui, area, 0xFF14171A, line);
        ui.g.fill(area.x(), area.y(), area.w(), 2, opaque(faction));
        return area.inset(8, 9, 8, 8);
    }

    @Override
    public Rect tabArea(Ui ui, Frame frame, java.util.List<String> labels, int index) {
        if (!frame.labels()) {
            return super.tabArea(ui, frame, labels, index);
        }
        int natural = labels.stream().mapToInt(label -> ui.g.textWidth(label) + 22).sum();
        double spare = (Math.min(frame.nav().w(), natural + labels.size() * 16) - natural) / (double) labels.size();
        double x = frame.nav().x();
        for (int i = 0; i < index; i++) {
            x += ui.g.textWidth(labels.get(i)) + 22 + spare;
        }
        int left = (int) Math.round(x);
        return new Rect(left, frame.nav().y(), (int) Math.round(x + ui.g.textWidth(labels.get(index)) + 22 + spare) - left, frame.nav().h());
    }

    @Override
    public void tab(Ui ui, Rect area, String icon, String label, boolean active, boolean hot, int faction, Frame frame) {
        if (active) {
            ui.g.fill(area.x(), area.y(), area.w(), area.h(), RAISED);
            ui.g.fill(area.x(), area.bottom() - 2, area.w(), 3, opaque(faction));
        }
        int ink = active ? heading : hot ? text : muted;
        int inner = frame.labels() ? Icons.SIZE + 5 + Math.min(area.w() - 18, ui.g.textWidth(label)) : Icons.SIZE;
        int x = area.x() + Math.max(2, (area.w() - inner) / 2);
        Icons.draw(ui.g, icon, x, area.y() + 8, ink);
        if (frame.labels()) {
            ui.g.text(ui.fit(label, area.w() - 18), x + Icons.SIZE + 5, area.y() + 8, ink, false);
        }
    }

    @Override
    public void panel(Ui ui, Rect area) {
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), RAISED);
        for (int corner = 0; corner < 4; corner++) {
            int x = (corner & 1) == 0 ? area.x() : area.right() - 4;
            int y = corner < 2 ? area.y() : area.bottom() - 1;
            ui.g.fill(x, y, 4, 1, 0xFF59626A);
            ui.g.fill((corner & 1) == 0 ? area.x() : area.right() - 1, corner < 2 ? area.y() : area.bottom() - 4, 1, 4, 0xFF59626A);
        }
    }

    @Override
    public void button(Ui ui, Rect area, Ui.Tone tone, boolean enabled, boolean hot) {
        int fill = !enabled ? 0xFF181B1E : switch (tone) {
            case PRIMARY -> hot ? 0xFFE8C684 : accent;
            case DANGER -> hot ? 0xFF6E3227 : 0xFF54271F;
            case QUIET -> hot ? RAISED_HOT : RAISED;
            case PLAIN -> hot ? 0xFF3A4147 : 0xFF2D3338;
        };
        ui.g.fill(area.x(), area.y(), area.w(), area.h(), fill);
        if (enabled && tone != Ui.Tone.PRIMARY) {
            outline(ui, area, hot ? 0xFF59626A : line);
        }
    }

    @Override
    public int buttonText(Ui.Tone tone, boolean enabled, boolean hot) {
        return !enabled ? 0xFF697075 : tone == Ui.Tone.PRIMARY ? onAccent : tone == Ui.Tone.DANGER ? 0xFFF6D3CA : hot ? heading : text;
    }

    @Override
    public void field(Ui ui, Rect area, boolean focused, boolean enabled) {
        box(ui, area, enabled ? track : RAISED, focused ? focus : line);
    }

    @Override
    public void row(Ui ui, Rect area, boolean hot, boolean selected) {
        ui.g.fill(area.x(), area.y(), area.w(), area.h() - 1, selected ? 0xFF323940 : hot ? RAISED_HOT : RAISED);
    }
}
