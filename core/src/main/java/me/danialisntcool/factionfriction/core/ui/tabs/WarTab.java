package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Clock;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.WarAction;
import me.danialisntcool.factionfriction.core.ui.Dialogs;
import me.danialisntcool.factionfriction.core.ui.FactionSheet;
import me.danialisntcool.factionfriction.core.ui.Hud;
import me.danialisntcool.factionfriction.core.ui.Letters;
import me.danialisntcool.factionfriction.core.ui.Look;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;
import me.danialisntcool.factionfriction.core.war.War;
import me.danialisntcool.factionfriction.core.war.WarRecord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class WarTab implements Pane {
    private static final int ROW = 27;
    private static final int SIEGE = 72;

    private final ClientState state;
    private UUID chosen;
    private boolean history;

    public WarTab(ClientState state) {
        this.state = state;
    }

    @Override
    public void draw(Ui ui, Rect body) {
        Rect top = body.top(18);
        int x = top.x();
        for (int i = 0; i < 2; i++) {
            boolean past = i == 1;
            String label = ui.t(past ? "war.history" : "war.current");
            int width = ui.g.textWidth(label) + 14;
            if (ui.button("war:page" + i, new Rect(x, top.y(), width, 18), label, history == past ? Ui.Tone.PLAIN : Ui.Tone.QUIET, true)) {
                history = past;
            }
            x += width + 2;
        }
        if (ui.button("war:declare", top.end(ui.g.textWidth(ui.t("war.declare")) + 20), ui.t("war.declare"), Ui.Tone.DANGER,
            state.can(Permission.SIEGE) && state.rules.wars.get() && state.cards().size() > 1)) {
            FactionSheet.choose(ui, state, ui.t("war.choose"), card -> !card.id().equals(state.self().faction())
                && state.stance(card.id()) != ToClient.Stance.ALLIED && state.warWith(card.id()) == null, id -> FactionSheet.declare(ui, state, id));
        }
        Rect area = body.below(18 + Look.GAP);
        if (history) {
            history(ui, area);
            return;
        }
        var wars = state.wars().stream().sorted(Comparator.comparing((ToClient.WarView war) -> war.side(state.self().faction()) == null)
            .thenComparing(ToClient.WarView::declaredAt, Comparator.reverseOrder())).toList();
        if (wars.isEmpty()) {
            guide(ui, area);
            return;
        }
        ToClient.WarView open = wars.stream().filter(war -> war.id().equals(chosen)).findFirst().orElse(wars.get(0));
        if (area.w() < 300) {
            int listed = wars.size() == 1 ? 0 : Look.HEADER + 2 + ROW;
            if (listed > 0) {
                list(ui, area.top(listed), wars, open);
            }
            details(ui, listed == 0 ? area : area.below(listed + Look.GAP), open);
            return;
        }
        int side = Math.min(136, area.w() * 2 / 5);
        list(ui, area.left(side), wars, open);
        details(ui, area.after(side + Look.GAP), open);
    }

    private void guide(Ui ui, Rect area) {
        Rect inner = ui.look.section(ui, area, ui.t("war.none"), "");
        int y = inner.y();
        for (int step = 1; step <= 4; step++) {
            ui.g.fill(inner.x(), y, 15, 15, ui.look.accent);
            ui.textCenter(Integer.toString(step), new Rect(inner.x(), y, 15, 15), ui.look.onAccent);
            ui.text(ui.t("war.step" + step), inner.x() + 22, y, inner.w() - 22, ui.look.heading);
            y = ui.paragraph(ui.t("war.step" + step + ".detail"), inner.x() + 22, y + 10, inner.w() - 22, ui.look.muted) + 7;
            if (y + 20 > inner.bottom()) {
                return;
            }
        }
    }

    private void list(Ui ui, Rect area, List<ToClient.WarView> wars, ToClient.WarView open) {
        ui.look.section(ui, area, ui.t("war.wars"), Integer.toString(wars.size()));
        Rect list = area.inset(1, Look.HEADER + 1, 1, 1);
        int offset = ui.scrollArea("wars", list, wars.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < wars.size(); i++) {
            ToClient.WarView war = wars.get(i);
            FactionCard attacker = state.card(war.attacker());
            FactionCard defender = state.card(war.defender());
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, Ui.across(list, wars.size() * ROW), ROW);
            if (attacker == null || defender == null) {
                continue;
            }
            ui.look.row(ui, row, ui.hover(row), war == open);
            ui.flag(attacker.texture(), new Rect(row.x() + 5, row.y() + 5, 16, 16), false);
            ui.flag(defender.texture(), new Rect(row.x() + 23, row.y() + 5, 16, 16), false);
            ui.text(attacker.tag() + " : " + defender.tag(), row.x() + 44, row.y() + 5, row.w() - 48, ui.look.heading);
            boolean own = war.side(state.self().faction()) != null;
            ui.text(ui.t(war.stage() == War.Stage.REVIEW ? "war.review" : own ? "war.yours" : "war.others"), row.x() + 44, row.y() + 15, row.w() - 48,
                own ? ui.look.bad : ui.look.muted);
            if (ui.pressed(row, 0)) {
                ui.sound();
                chosen = war.id();
            }
        }
        ui.unclip();
    }

    private void details(Ui ui, Rect area, ToClient.WarView war) {
        FactionCard attacker = state.card(war.attacker());
        FactionCard defender = state.card(war.defender());
        if (attacker == null || defender == null) {
            return;
        }
        Rect inner = ui.look.section(ui, area, ui.t("war.title", attacker.name(), defender.name()), Letters.ago(ui, war.declaredAt()));
        Rect content = inner.inset(0, 0, 0, 24);
        UUID own = state.self().faction();
        var siege = state.sieges().stream().filter(view -> view.war().equals(war.id())).findFirst().orElse(null);
        int height = 36 + ui.wrap(war.reason(), content.w() - 16).size() * 10 + 20 + 40 + (siege == null ? 26 : SIEGE + 8);
        int offset = ui.scrollArea("war:details", content, height);
        ui.clip(content);
        int width = content.w() - (height > content.h() ? 6 : 0);
        int y = content.y() - offset;
        side(ui, new Rect(content.x(), y, width / 2 - 14, 36), attacker, "war.attacker", false);
        side(ui, new Rect(content.x() + width / 2 + 14, y, width - width / 2 - 14, 36), defender, "war.defender", true);
        ui.textCenter(war.attackWins() + " : " + war.defenseWins(), new Rect(content.x() + width / 2 - 14, y + 10, 28, 10), ui.look.heading);
        ui.tip(new Rect(content.x() + width / 2 - 14, y + 6, 28, 18), ui.t("war.siege_wins"));
        y += 34;
        ui.text(ui.t("war.reason"), content.x(), y, ui.look.muted);
        y += 11;
        int lines = ui.wrap(war.reason(), width - 12).size();
        ui.g.fill(content.x(), y - 1, 2, lines * 10, ui.look.bad);
        y = ui.paragraph(war.reason(), content.x() + 8, y, width - 12, ui.look.text) + 6;
        y = allies(ui, new Rect(content.x(), y, width, 30), war);
        if (siege != null) {
            Rect card = new Rect(content.x(), y, width, SIEGE);
            ui.g.fill(card.x(), card.y(), card.w(), card.h(), 0xFFE7DBBE);
            siege(ui, state, card.inset(6), siege);
        } else {
            long wait = war.siegesAt() - System.currentTimeMillis();
            String status = war.stage() == War.Stage.REVIEW ? ui.t("war.review_detail")
                : wait > 0 ? ui.t("war.grace", Clock.text(wait / 1000)) : ui.t("war.no_siege");
            ui.paragraph(status, content.x(), y, width, ui.look.muted);
        }
        ui.unclip();
        orders(ui, ui.look.bar(ui, area, 25), war, own);
    }

    private void side(Ui ui, Rect area, FactionCard card, String role, boolean right) {
        Rect flag = right ? area.end(26).top(26) : area.left(26).top(26);
        ui.flag(card.texture(), flag, true);
        int room = area.w() - 32;
        if (right) {
            ui.textEnd(ui.fit(card.name(), room), flag.x() - 6, area.y() + 4, ui.look.heading);
            ui.textEnd(ui.t(role), flag.x() - 6, area.y() + 15, ui.look.muted);
        } else {
            ui.text(card.name(), flag.right() + 6, area.y() + 4, room, ui.look.heading);
            ui.text(ui.t(role), flag.right() + 6, area.y() + 15, room, ui.look.muted);
        }
        if (ui.pressed(flag, 0)) {
            ui.sound();
            FactionSheet.open(ui, state, card.id());
        }
    }

    private int allies(Ui ui, Rect area, ToClient.WarView war) {
        ui.text(ui.t("war.allies"), area.x(), area.y(), ui.look.muted);
        helpers(ui, area.below(11).left(area.w() / 2 - 14), war.attackAllies(), war, war.attacker());
        helpers(ui, area.below(11).after(area.w() / 2 + 14), war.defendAllies(), war, war.defender());
        return area.y() + 34;
    }

    private void helpers(Ui ui, Rect area, List<UUID> joined, ToClient.WarView war, UUID leader) {
        var shown = new ArrayList<>(joined);
        boolean own = leader.equals(state.self().faction());
        if (own) {
            war.asked().stream().filter(id -> state.stance(id) == ToClient.Stance.ALLIED && !shown.contains(id)).forEach(shown::add);
        }
        if (shown.isEmpty()) {
            ui.text(ui.t("war.no_allies"), area.x(), area.y() + 4, area.w(), ui.look.text);
        }
        for (int i = 0; i < shown.size() && (i + 1) * 20 <= area.w(); i++) {
            FactionCard card = state.card(shown.get(i));
            if (card == null) {
                continue;
            }
            Rect flag = new Rect(area.x() + i * 20, area.y(), 16, 16);
            boolean waiting = !joined.contains(card.id());
            ui.g.image(card.texture(), flag.x(), flag.y(), 16, 16, 0, 0, 1, 1, waiting ? 0x60FFFFFF : 0xFFFFFFFF);
            ui.tip(flag, card.name() + "\n" + ui.t(waiting ? "war.ally_asked" : "war.ally_joined"));
        }
    }

    private void orders(Ui ui, Rect bar, ToClient.WarView war, UUID own) {
        if (own == null || war.side(own) == null) {
            ui.text(ui.t("war.watching"), bar.x(), bar.y() + 5, bar.w(), ui.look.muted);
            return;
        }
        boolean may = state.can(Permission.SIEGE);
        int right = bar.right();
        if (!war.leads(own)) {
            order(ui, right, bar, bar.w(), war, WarAction.STOP_HELPING, Ui.Tone.DANGER, may, "war.stop_detail");
            return;
        }
        if (war.stage() == War.Stage.REVIEW) {
            order(ui, right, bar, bar.w(), war, WarAction.WITHDRAW, Ui.Tone.DANGER, may, null);
            return;
        }
        boolean offered = own.equals(war.peaceOffer());
        boolean received = war.peaceOffer() != null && !offered;
        WarAction peace = offered ? WarAction.WITHDRAW_PEACE : WarAction.OFFER_PEACE;
        int widest = ui.widestChoice(bar.w(), ui.t(key(WarAction.SURRENDER)), ui.t(received ? "war.accept_peace" : key(peace)), ui.t(key(WarAction.CALL_ALLIES)));
        if (state.rules.surrender.get()) {
            right = order(ui, right, bar, widest, war, WarAction.SURRENDER, Ui.Tone.DANGER, may, "war.surrender_detail");
        }
        right = received ? ui.choice("war:accept_peace", right, bar.y(), widest, ui.t("war.accept_peace"), Ui.Tone.PRIMARY, may,
            () -> state.send(new ToServer.WarOrder(war.id(), WarAction.OFFER_PEACE)))
            : order(ui, right, bar, widest, war, peace, Ui.Tone.QUIET, may, null);
        if (state.rules.allyJoin.get()) {
            order(ui, right, bar, widest, war, WarAction.CALL_ALLIES, Ui.Tone.PLAIN, may, null);
        }
    }

    private static String key(WarAction action) {
        return "war." + action.name().toLowerCase(Locale.ROOT);
    }

    private int order(Ui ui, int right, Rect bar, int widest, ToClient.WarView war, WarAction action, Ui.Tone tone, boolean may, String confirm) {
        String key = key(action);
        return ui.choice("war:" + action, right, bar.y(), widest, ui.t(key), tone, may, () -> {
            Runnable send = () -> state.send(new ToServer.WarOrder(war.id(), action));
            if (confirm == null) {
                send.run();
            } else {
                Dialogs.confirm(ui, ui.t(key), ui.t(confirm), ui.t(key), true, state.own().color(), send);
            }
        });
    }

    private void history(Ui ui, Rect area) {
        var records = state.warLog();
        ui.look.section(ui, area, ui.t("war.history"), Integer.toString(records.size()));
        Rect list = area.inset(1, Look.HEADER + 1, 1, 1);
        if (records.isEmpty()) {
            ui.paragraph(ui.t("war.no_history"), list.x() + 6, list.y() + 6, list.w() - 12, ui.look.muted);
            return;
        }
        int offset = ui.scrollArea("war:history", list, records.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < records.size(); i++) {
            WarRecord record = records.get(i);
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, Ui.across(list, records.size() * ROW), ROW);
            ui.look.row(ui, row, ui.hover(row), false);
            String day = Letters.day(ui, record.endedAt());
            ui.textEnd(day, row.right() - 6, row.y() + 5, ui.look.muted);
            ui.textEnd(record.attackWins() + " : " + record.defenseWins(), row.right() - 6, row.y() + 15, ui.look.text);
            ui.text(ui.t("war.title", record.attackerName(), record.defenderName()), row.x() + 7, row.y() + 5, row.w() - 20 - ui.g.textWidth(day), ui.look.heading);
            String winner = record.outcome() == War.Outcome.ATTACKERS ? record.attackerName() : record.defenderName();
            ui.text(ui.t("war.outcome." + record.outcome().name().toLowerCase(Locale.ROOT), winner), row.x() + 7, row.y() + 15, row.w() - 60, ui.look.muted);
            ui.tip(row, ui.t("war.reason") + "\n" + String.join("\n", ui.wrap(record.reason(), 200)));
        }
        ui.unclip();
    }

    public static void siege(Ui ui, ClientState state, Rect area, ToClient.SiegeView siege) {
        FactionCard attacker = state.card(siege.attacker());
        FactionCard defender = state.card(siege.defender());
        if (attacker == null || defender == null) {
            return;
        }
        int half = area.w() / 2 - 24;
        String attack = Integer.toString(siege.attackScore());
        String defense = Integer.toString(siege.defenseScore());
        ui.text(attacker.name(), area.x(), area.y(), half - ui.g.textWidth(attack) - 5, ui.look.text);
        ui.textEnd(attack, area.x() + half, area.y(), ui.look.heading);
        ui.textEnd(ui.fit(defender.name(), half - ui.g.textWidth(defense) - 5), area.right(), area.y(), ui.look.text);
        ui.text(defense, area.right() - half, area.y(), ui.look.heading);
        ui.textCenter(Clock.text(state.secondsLeft(siege)), new Rect(area.x() + area.w() / 2 - 20, area.y(), 40, 8), ui.look.heading);
        Hud.bar(ui.g, siege, attacker, defender, new Rect(area.x(), area.y() + 12, area.w(), 7));
        int y = ui.paragraph(objective(state, siege), area.x(), area.y() + 24, area.w(), ui.look.text) + 3;
        String place = "X " + siege.target().centerX() + "  Z " + siege.target().centerZ();
        ui.text(siege.campStrength() > 0 ? ui.t("siege.camp", siege.campHealth(), siege.campStrength()) : "", area.x(), y,
            area.w() - ui.g.textWidth(place) - 8, ui.look.muted);
        ui.textEnd(place, area.right(), y, ui.look.muted);
    }

    public static String objective(ClientState state, ToClient.SiegeView siege) {
        if (siege.awaited() != null) {
            FactionCard awaited = state.card(siege.awaited());
            boolean own = siege.awaited().equals(state.self().faction());
            return state.port.translate(own ? "siege.paused.own" : "siege.paused", awaited == null ? "?" : awaited.name());
        }
        if (siege.preparing()) {
            return state.port.translate("siege.preparing");
        }
        var war = state.war(siege.war());
        boolean attacking = war != null && siege.attacker().equals(war.side(state.self().faction()));
        String goal = siege.tableInReach() ? "table" : "hold";
        return state.port.translate("siege.goal." + goal + (attacking ? ".attack" : ".defend"), siege.tableInReach() ? siege.tableLeft() : siege.goal());
    }
}
