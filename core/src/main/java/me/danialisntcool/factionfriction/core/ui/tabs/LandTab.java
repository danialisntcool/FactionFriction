package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.ui.MapPane;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

public final class LandTab implements Pane {
    private final MapPane map;

    public LandTab(ClientState state) {
        map = new MapPane(state, false);
    }

    @Override
    public void draw(Ui ui, Rect body) {
        map.draw(ui, body);
    }
}
