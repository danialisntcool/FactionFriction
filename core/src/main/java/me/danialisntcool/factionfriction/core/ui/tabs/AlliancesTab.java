package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToClient.Stance;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.AllyAction;
import me.danialisntcool.factionfriction.core.ui.FactionSheet;
import me.danialisntcool.factionfriction.core.ui.Field;
import me.danialisntcool.factionfriction.core.ui.Look;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

import java.util.Comparator;
import java.util.Locale;

public final class AlliancesTab implements Pane {
    private static final int ROW = 27;

    private final ClientState state;
    private final Field search = new Field(32, "");

    public AlliancesTab(ClientState state) {
        this.state = state;
    }

    private static int order(Stance stance) {
        return switch (stance) {
            case RECEIVED -> 0;
            case ALLIED -> 1;
            case SENT -> 2;
            case NEUTRAL -> 3;
        };
    }

    @Override
    public void draw(Ui ui, Rect body) {
        ui.field("alliances:search", body.top(18), search, ui.t("alliances.search"), true);
        String wanted = search.get().toLowerCase(Locale.ROOT);
        long allied = state.self().stances().stream().filter(view -> view.stance() == Stance.ALLIED).count();
        var others = state.cards().stream().filter(card -> !card.id().equals(state.self().faction()))
            .filter(card -> card.name().toLowerCase(Locale.ROOT).contains(wanted) || card.tag().toLowerCase(Locale.ROOT).contains(wanted))
            .sorted(Comparator.comparingInt((FactionCard card) -> order(state.stance(card.id())))
                .thenComparing(FactionCard::name, String.CASE_INSENSITIVE_ORDER)).toList();
        Rect area = body.below(18 + Look.GAP);
        ui.look.section(ui, area, ui.t("alliances.factions"), ui.t("alliances.count", allied, state.rules.allyLimit.get()));
        Rect list = area.inset(1, Look.HEADER + 1, 1, 1);
        if (others.isEmpty()) {
            ui.paragraph(ui.t(wanted.isEmpty() ? "alliances.empty" : "alliances.no_match"), list.x() + 6, list.y() + 6, list.w() - 12, ui.look.muted);
            return;
        }
        int offset = ui.scrollArea("alliances", list, others.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < others.size(); i++) {
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, Ui.across(list, others.size() * ROW), ROW);
            if (row.bottom() >= list.y() && row.y() <= list.bottom()) {
                faction(ui, row, others.get(i));
            }
        }
        ui.unclip();
    }

    private void faction(Ui ui, Rect row, FactionCard card) {
        ui.look.row(ui, row, ui.hover(row), false);
        ui.flag(card.texture(), new Rect(row.x() + 5, row.y() + 4, 18, 18), false);
        Stance stance = state.stance(card.id());
        boolean may = state.can(Permission.DIPLOMACY);
        ToClient.WarView war = state.warWith(card.id());
        int right = row.right() - 5;
        if (war == null) {
            switch (stance) {
                case NEUTRAL -> right = action(ui, right, row, card, AllyAction.OFFER, Ui.Tone.QUIET, may);
                case SENT -> right = action(ui, right, row, card, AllyAction.WITHDRAW, Ui.Tone.QUIET, may);
                case ALLIED -> right = action(ui, right, row, card, AllyAction.END, Ui.Tone.QUIET, may);
                case RECEIVED -> {
                    right = action(ui, right, row, card, AllyAction.DECLINE, Ui.Tone.QUIET, may);
                    right = action(ui, right, row, card, AllyAction.ACCEPT, Ui.Tone.PRIMARY, may);
                }
            }
        }
        int x = row.x() + 30;
        String standing = war != null ? ui.t("stance.war") : stance == Stance.NEUTRAL ? "" : ui.t("stance." + stance.name().toLowerCase(Locale.ROOT));
        if (!standing.isEmpty()) {
            right = ui.look.chip(ui, standing, right - 2, row.y() + 8, war != null ? ui.look.bad : stance == Stance.ALLIED ? ui.look.good : ui.look.accent) - 4;
        }
        ui.text(card.name(), x, row.y() + 5, right - x - 4, ui.look.heading);
        ui.text(state.port.count("menu.members", card.members(), card.members()) + ", " + state.port.count("menu.chunks", card.land(), card.land()),
            x, row.y() + 15, right - x - 4, ui.look.muted);
        Rect name = new Rect(row.x(), row.y(), right - row.x(), row.h());
        ui.tip(name, ui.t("alliances.open"));
        if (ui.pressed(name, 0)) {
            ui.sound();
            FactionSheet.open(ui, state, card.id());
        }
    }

    private int action(Ui ui, int right, Rect row, FactionCard card, AllyAction action, Ui.Tone tone, boolean may) {
        return ui.choice("alliance:" + action + card.id(), right, row.y() + 5, ui.t("alliance." + action.name().toLowerCase(Locale.ROOT)), tone, may,
            () -> state.send(new ToServer.Alliance(card.id(), action)));
    }
}
