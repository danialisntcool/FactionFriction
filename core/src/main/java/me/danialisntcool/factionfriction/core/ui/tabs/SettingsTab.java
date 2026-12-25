package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.ui.AdminView;
import me.danialisntcool.factionfriction.core.ui.Look;
import me.danialisntcool.factionfriction.core.ui.OptionsPane;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

public final class SettingsTab implements Pane {
    private final ClientState state;
    private final OptionsPane mine;
    private final OptionsPane rules;
    private boolean server;

    public SettingsTab(ClientState state) {
        this.state = state;
        this.mine = new OptionsPane(state, true);
        this.rules = new OptionsPane(state, false);
    }

    @Override
    public void draw(Ui ui, Rect body) {
        Rect top = body.top(18);
        int x = top.x();
        for (int i = 0; i < 2; i++) {
            boolean shared = i == 1;
            String label = ui.t(shared ? "settings.server" : "settings.mine");
            int width = ui.g.textWidth(label) + 14;
            if (ui.button("settings:" + i, new Rect(x, top.y(), width, 18), label, server == shared ? Ui.Tone.PLAIN : Ui.Tone.QUIET, true)) {
                server = shared;
            }
            x += width + 2;
        }
        if (state.operator() && ui.button("settings:admin", top.end(ui.g.textWidth(ui.t("admin.title")) + 18), ui.t("admin.title"), Ui.Tone.PRIMARY, true)) {
            state.port.show(new AdminView(state));
        }
        (server ? rules : mine).draw(ui, body.below(18 + Look.GAP), !server || state.operator());
    }
}
