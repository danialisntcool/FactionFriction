package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.Dialogs;
import me.danialisntcool.factionfriction.core.ui.Hud;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;
import me.danialisntcool.factionfriction.core.war.SiegeRecord;

import java.util.Comparator;
import java.util.Locale;

public final class WarTab implements Pane {
    private static final int CARD = 88;
    private static final int ROW = 24;

    private final ClientState state;

    public WarTab(ClientState state) {
        this.state = state;
    }

    public static String clock(int seconds) {
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    @Override
    public void draw(Ui ui, Rect body) {
        ui.text(ui.t("war.title"), body.x(), body.y() + 1, body.w() - 40, ui.look.heading);
        Rect area = body.below(18);
        var sieges = state.sieges().stream().sorted(Comparator.comparing(siege -> !siege.participant())).toList();
        int intro = sieges.isEmpty() ? ui.wrap(ui.t("war.how"), area.w() - 6).size() * 10 + 10 : 0;
        int content = intro + sieges.size() * (CARD + 6) + 14 + Math.max(1, state.log().size()) * ROW;
        int offset = ui.scrollArea("war", area, content);
        ui.clip(area);
        int y = area.y() - offset;
        if (sieges.isEmpty()) {
            ui.paragraph(ui.t("war.how"), area.x(), y, area.w() - 6, ui.look.text);
            y += intro;
        }
        for (ToClient.SiegeView view : sieges) {
            Rect card = new Rect(area.x(), y, area.w() - 6, CARD);
            ui.look.panel(ui, card);
            siege(ui, state, card.inset(6), view);
            y += CARD + 6;
        }
        ui.text(ui.t("war.log"), area.x(), y + 2, ui.look.heading);
        y += 14;
        if (state.log().isEmpty()) {
            ui.text(ui.t("war.no_log"), area.x(), y + 4, area.w() - 6, ui.look.muted);
        }
        for (SiegeRecord entry : state.log()) {
            Rect row = new Rect(area.x(), y, area.w() - 6, ROW);
            if (row.bottom() >= area.y() && row.y() <= area.bottom()) {
                record(ui, row, entry);
            }
            y += ROW;
        }
        ui.unclip();
    }

    private void record(Ui ui, Rect row, SiegeRecord entry) {
        ui.look.row(ui, row, false, false);
        String score = entry.attackScore() + " : " + entry.defenseScore();
        ui.textEnd(score, row.right() - 5, row.y() + 3, ui.look.heading);
        ui.textEnd(OverviewTab.day(entry.endedAt()), row.right() - 5, row.y() + 13, ui.look.muted);
        int room = row.w() - 90;
        ui.text(ui.t("war.against", entry.attackerName(), entry.defenderName()), row.x() + 4, row.y() + 3, room, ui.look.text);
        ui.text(ui.t("war.outcome." + entry.outcome().name().toLowerCase(Locale.ROOT)), row.x() + 4, row.y() + 13, room, ui.look.muted);
    }

    public static void siege(Ui ui, ClientState state, Rect area, ToClient.SiegeView siege) {
        FactionCard attacker = state.card(siege.attacker());
        FactionCard defender = state.card(siege.defender());
        if (attacker == null || defender == null) {
            return;
        }
        ui.flag(attacker.texture(), new Rect(area.x(), area.y(), 24, 24), siege.participant());
        ui.flag(defender.texture(), new Rect(area.right() - 24, area.y(), 24, 24), siege.participant());
        int half = area.w() / 2 - 48;
        ui.text(attacker.name(), area.x() + 30, area.y() + 3, half, ui.look.heading);
        ui.text(Integer.toString(siege.attackScore()), area.x() + 30, area.y() + 14, ui.look.text);
        ui.textEnd(ui.fit(defender.name(), half), area.right() - 30, area.y() + 3, ui.look.heading);
        ui.textEnd(Integer.toString(siege.defenseScore()), area.right() - 30, area.y() + 14, ui.look.text);
        String clock = clock(state.secondsLeft(siege));
        ui.textCenter(clock, new Rect(area.x() + area.w() / 2 - 20, area.y() + 8, 40, 9), ui.look.heading);
        Hud.bar(ui.g, siege, attacker, defender, new Rect(area.x(), area.y() + 29, area.w(), 7));
        String place = "X " + siege.target().centerX() + "  Z " + siege.target().centerZ();
        String status = siege.preparing() ? ui.t("war.preparing") : ui.t("war.goal", siege.goal());
        ui.text(status, area.x(), area.y() + 42, area.w() / 2, ui.look.text);
        ui.textEnd(place, area.right(), area.y() + 42, ui.look.muted);
        if (siege.campStrength() > 0) {
            ui.text(ui.t("war.camp", siege.campHealth(), siege.campStrength()), area.x(), area.y() + 54, area.w() / 2, ui.look.muted);
        }
        var own = state.self().faction();
        boolean involved = own != null && (own.equals(siege.attacker()) || own.equals(siege.defender()));
        if (involved && state.rules.surrender.get()) {
            Rect button = new Rect(area.right() - 76, area.y() + 56, 76, 18);
            if (ui.button("surrender:" + siege.id(), button, ui.t("war.surrender"), Ui.Tone.DANGER, state.can(Permission.SIEGE))) {
                Dialogs.confirm(ui, ui.t("war.surrender"), ui.t("war.surrender_detail"), ui.t("war.surrender"), true, state.own().color(),
                    () -> state.send(new ToServer.Surrender(siege.id())));
            }
        }
    }
}
