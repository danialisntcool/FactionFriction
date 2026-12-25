package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.net.ToServer;

import java.util.List;
import java.util.UUID;

public final class InvitesView extends View {
    private static final int ROW = 28;

    private final ClientState state;

    public InvitesView(ClientState state) {
        this.state = state;
    }

    @Override
    public void draw(Ui ui) {
        ui.look.dim(ui);
        Rect area = ui.look.sheet(ui, new Rect(0, 0, ui.width, ui.height).center(Math.min(320, ui.width - 12), 190), 0x8C311D);
        ui.text(ui.t("invites.title"), area.x(), area.y() + 1, area.w() - 20, ui.look.heading);
        if (ui.iconButton("invites:close", new Rect(area.right() - 11, area.y() - 3, 15, 15), "close", ui.t("action.close"), false, true)) {
            ui.port.close();
        }
        int y = ui.paragraph(ui.t("invites.detail"), area.x(), area.y() + 20, area.w(), ui.look.text) + 4;
        list(ui, state, new Rect(area.x(), y, area.w(), area.bottom() - y));
    }

    static void list(Ui ui, ClientState state, Rect area) {
        List<UUID> invites = state.self().invites();
        ui.look.section(ui, area, ui.t("invites.list"), Integer.toString(invites.size()));
        Rect list = area.inset(1, Look.HEADER + 1, 1, 1);
        if (invites.isEmpty()) {
            ui.paragraph(ui.t("invites.none"), list.x() + 6, list.y() + 6, list.w() - 12, ui.look.muted);
            return;
        }
        int offset = ui.scrollArea("invites", list, invites.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < invites.size(); i++) {
            FactionCard card = state.card(invites.get(i));
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, Ui.across(list, invites.size() * ROW), ROW);
            if (card == null || row.bottom() < list.y() || row.y() > list.bottom()) {
                continue;
            }
            ui.look.row(ui, row, false, false);
            ui.flag(card.texture(), new Rect(row.x() + 6, row.y() + 5, 18, 18), false);
            int right = ui.choice("skip:" + card.id(), row.right() - 5, row.y() + 5, ui.t("action.decline"), Ui.Tone.QUIET, true,
                () -> state.send(new ToServer.AnswerInvite(card.id(), false)));
            right = ui.choice("join:" + card.id(), right, row.y() + 5, ui.t("action.join"), Ui.Tone.PRIMARY, true,
                () -> state.send(new ToServer.AnswerInvite(card.id(), true)));
            ui.text(card.name(), row.x() + 31, row.y() + 6, right - row.x() - 36, ui.look.heading);
            ui.text(state.port.count("menu.members", card.members(), card.members()), row.x() + 31, row.y() + 16, right - row.x() - 36, ui.look.muted);
        }
        ui.unclip();
    }
}
