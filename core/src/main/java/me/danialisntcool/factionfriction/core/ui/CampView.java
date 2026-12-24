package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.tabs.WarTab;

public final class CampView extends View {
    private static final int CELL = 18;
    private static final int REACH = 3;

    private final ClientState state;
    private final ToClient.Camp camp;
    private ToClient.Target chosen;

    public CampView(ClientState state, ToClient.Camp camp) {
        this.state = state;
        this.camp = camp;
        this.chosen = camp.targets().stream().filter(target -> target.problem().isEmpty()).findFirst()
            .orElse(camp.targets().isEmpty() ? null : camp.targets().get(0));
    }

    @Override
    public void draw(Ui ui) {
        FactionCard own = state.own();
        int faction = own == null ? 0x8A3B22 : own.color();
        ui.g.fill(0, 0, ui.width, ui.height, 0x90000000);
        ToClient.SiegeView siege = state.sieges().stream().filter(view -> view.camp().equals(camp.site())).findFirst().orElse(null);
        Rect area = ui.look.sheet(ui, new Rect(0, 0, ui.width, ui.height).center(Math.min(340, ui.width - 12), siege == null ? 196 : 124), faction);
        ui.text(ui.t("camp.title"), area.x(), area.y() + 1, area.w() - 20, ui.look.heading);
        if (ui.iconButton("camp:close", new Rect(area.right() - 15, area.y() - 2, 15, 15), "close", ui.t("action.close"), false, true)) {
            ui.port.close();
        }
        if (siege != null) {
            WarTab.siege(ui, state, area.below(18), siege);
            return;
        }
        Rect map = new Rect(area.x(), area.y() + 18, CELL * (REACH * 2 + 1), CELL * (REACH * 2 + 1));
        grid(ui, map);
        side(ui, area.inset(map.w() + 12, 18, 0, 0), faction);
    }

    private void grid(Ui ui, Rect map) {
        ChunkRef center = camp.site().chunk();
        ui.g.fill(map.x(), map.y(), map.w(), map.h(), 0xFF2A2E2B);
        for (int dz = -REACH; dz <= REACH; dz++) {
            for (int dx = -REACH; dx <= REACH; dx++) {
                ChunkRef chunk = center.offset(dx, dz);
                Rect cell = new Rect(map.x() + (dx + REACH) * CELL, map.y() + (dz + REACH) * CELL, CELL - 1, CELL - 1);
                FactionCard card = state.card(state.land.owner(chunk.world(), chunk.x(), chunk.z()));
                ui.g.fill(cell.x(), cell.y(), cell.w(), cell.h(), card == null ? 0xFF3A403C : 0xFF000000 | card.color());
                if (dx == 0 && dz == 0) {
                    Icons.draw(ui.g, "war", cell.x() + 4, cell.y() + 4, 0xFFFFD98A);
                }
                for (ToClient.Target target : camp.targets()) {
                    if (!target.chunk().equals(chunk)) {
                        continue;
                    }
                    Icons.draw(ui.g, "target", cell.x() + 4, cell.y() + 4, Look.readable(card == null ? 0 : card.color()));
                    if (target == chosen) {
                        ui.look.outline(ui, cell.inset(-1), 0xFFFFFFFF);
                    }
                    if (ui.pressed(cell, 0)) {
                        chosen = target;
                        ui.sound();
                    }
                }
            }
        }
    }

    private void side(Ui ui, Rect area, int faction) {
        if (chosen == null) {
            ui.paragraph(ui.t("camp.none"), area.x(), area.y(), area.w(), ui.look.text);
            return;
        }
        FactionCard defender = state.card(chosen.defender());
        if (defender != null) {
            ui.flag(defender.texture(), new Rect(area.x(), area.y(), 28, 28), false);
            ui.text(defender.name(), area.x() + 34, area.y() + 4, area.w() - 34, ui.look.heading);
            ui.text("X " + chosen.chunk().centerX() + "  Z " + chosen.chunk().centerZ(), area.x() + 34, area.y() + 16, area.w() - 34, ui.look.muted);
        }
        int y = area.y() + 36;
        if (chosen.problem().isEmpty()) {
            y = ui.paragraph(ui.t("camp.plan", WarTab.clock(state.rules.prepSeconds.get()), WarTab.clock(state.rules.siegeSeconds.get()),
                state.rules.goal.get()), area.x(), y, area.w(), ui.look.text);
        } else {
            y = ui.paragraph(ui.t("notice." + chosen.problem(), state.rules.claimMax.get()), area.x(), y, area.w(), ui.look.bad);
        }
        if (camp.targets().size() > 1) {
            ui.paragraph(ui.t("camp.choose"), area.x(), y + 4, area.w(), ui.look.muted);
        }
        if (ui.button("camp:declare", area.base(20), ui.t("camp.declare"), Ui.Tone.DANGER, chosen.problem().isEmpty())) {
            state.send(new ToServer.Declare(camp.site(), chosen.chunk()));
            ui.port.close();
        }
    }
}
