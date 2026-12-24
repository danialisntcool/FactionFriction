package me.danialisntcool.factionfriction.core.ui;

public final class Dialogs {
    public static void confirm(Ui ui, String title, String detail, String action, boolean dangerous, int faction, Runnable accepted) {
        ui.open(u -> {
            int lines = u.wrap(detail, 204).size();
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(220, 64 + lines * 10), faction);
            u.text(title, area.x(), area.y() + 1, area.w(), u.look.heading);
            u.paragraph(detail, area.x(), area.y() + 15, area.w(), u.look.text);
            Rect actions = area.base(18);
            if (u.button("dialog:cancel", actions.column(0, 2, 4), u.t("action.cancel"))) {
                u.dismiss();
            }
            if (u.button("dialog:accept", actions.column(1, 2, 4), action, dangerous ? Ui.Tone.DANGER : Ui.Tone.PRIMARY, true)) {
                u.dismiss();
                accepted.run();
            }
        });
    }

    public static void type(Ui ui, String title, String detail, String expected, String action, int faction, Runnable accepted) {
        var field = new Field(64, "");
        ui.open(u -> {
            int lines = u.wrap(detail, 204).size();
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(220, 88 + lines * 10), faction);
            u.text(title, area.x(), area.y() + 1, area.w(), u.look.heading);
            int y = u.paragraph(detail, area.x(), area.y() + 15, area.w(), u.look.text);
            u.field("dialog:confirm", new Rect(area.x(), y + 4, area.w(), 16), field, expected, true);
            Rect actions = area.base(18);
            if (u.button("dialog:cancel", actions.column(0, 2, 4), u.t("action.cancel"))) {
                u.dismiss();
            }
            if (u.button("dialog:accept", actions.column(1, 2, 4), action, Ui.Tone.DANGER, field.get().strip().equalsIgnoreCase(expected))) {
                u.dismiss();
                accepted.run();
            }
        });
    }

    private Dialogs() {}
}
