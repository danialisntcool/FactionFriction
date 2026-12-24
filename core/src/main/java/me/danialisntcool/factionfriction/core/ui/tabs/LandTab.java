package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.ui.MapPane;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

public final class LandTab implements Pane {
    private final MapPane map;

    public LandTab(ClientState state) {
        map = new MapPane(state);
    }

    @Override
    public void draw(Ui ui, Rect body) {
        boolean crowded = ui.look.frame(ui.width, ui.height, 7).corner().intersect(body).h() > 0;
        map.draw(ui, crowded ? body.below(18) : body);
        if (crowded) {
            ui.text(ui.t("tab.land"), body.x(), body.y() + 1, body.w() - 40, ui.look.heading);
        }
    }
}
