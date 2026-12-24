package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient.Stance;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.PactAction;
import me.danialisntcool.factionfriction.core.ui.Field;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

import java.util.Comparator;
import java.util.Locale;

public final class PactsTab implements Pane {
    private static final int ROW = 26;

    private final ClientState state;
    private final Field search = new Field(32, "");

    public PactsTab(ClientState state) {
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
        ui.text(ui.t("pacts.title"), body.x(), body.y() + 1, body.w() - 40, ui.look.heading);
        ui.field("pacts:search", body.below(16).top(18), search, ui.t("pacts.search"), true);
        String wanted = search.get().toLowerCase(Locale.ROOT);
        var others = state.cards().stream().filter(card -> !card.id().equals(state.self().faction()))
            .filter(card -> card.name().toLowerCase(Locale.ROOT).contains(wanted) || card.tag().toLowerCase(Locale.ROOT).contains(wanted))
            .sorted(Comparator.comparingInt((FactionCard card) -> order(state.stance(card.id())))
                .thenComparing(FactionCard::name, String.CASE_INSENSITIVE_ORDER)).toList();
        Rect list = body.below(40);
        if (others.isEmpty()) {
            ui.paragraph(ui.t(wanted.isEmpty() ? "pacts.empty" : "pacts.no_match"), list.x(), list.y(), list.w(), ui.look.muted);
            return;
        }
        int offset = ui.scrollArea("pacts", list, others.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < others.size(); i++) {
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, list.w() - 6, ROW);
            if (row.bottom() >= list.y() && row.y() <= list.bottom()) {
                faction(ui, row, others.get(i));
            }
        }
        ui.unclip();
    }

    private void faction(Ui ui, Rect row, FactionCard card) {
        ui.look.row(ui, row, ui.hover(row), false);
        ui.flag(card.texture(), new Rect(row.x() + 4, row.y() + 3, 18, 18), false);
        Stance stance = state.stance(card.id());
        boolean may = state.can(Permission.DIPLOMACY);
        int right = row.right() - 4;
        switch (stance) {
            case NEUTRAL -> right = action(ui, right, row, card, PactAction.OFFER, Ui.Tone.QUIET, may);
            case SENT -> right = action(ui, right, row, card, PactAction.WITHDRAW, Ui.Tone.QUIET, may);
            case ALLIED -> right = action(ui, right, row, card, PactAction.END, Ui.Tone.DANGER, may);
            case RECEIVED -> {
                right = action(ui, right, row, card, PactAction.DECLINE, Ui.Tone.QUIET, may);
                right = action(ui, right, row, card, PactAction.ACCEPT, Ui.Tone.PRIMARY, may);
            }
        }
        int x = row.x() + 28;
        int room = right - x - 6;
        ui.text(card.name(), x, row.y() + 4, room, ui.look.heading);
        String detail = state.port.count("menu.members", card.members(), card.members()) + ", " + state.port.count("menu.chunks", card.land(), card.land());
        if (stance != Stance.NEUTRAL) {
            detail = ui.t("stance." + stance.name().toLowerCase(Locale.ROOT)) + ", " + detail;
        }
        ui.text(detail, x, row.y() + 14, room, stance == Stance.ALLIED ? ui.look.good : ui.look.muted);
    }

    private int action(Ui ui, int right, Rect row, FactionCard card, PactAction action, Ui.Tone tone, boolean may) {
        String label = ui.t("pact." + action.name().toLowerCase(Locale.ROOT));
        int width = ui.g.textWidth(label) + 14;
        if (ui.button("pact:" + action + card.id(), new Rect(right - width, row.y() + 5, width, 15), label, tone, may)) {
            state.send(new ToServer.Pact(card.id(), action));
        }
        return right - width - 3;
    }
}
