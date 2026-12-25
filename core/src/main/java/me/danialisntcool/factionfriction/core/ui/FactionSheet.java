package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.war.War;

import java.util.Comparator;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class FactionSheet {
    private static final int ROW = 22;

    public static void open(Ui ui, ClientState state, UUID faction) {
        ui.open(u -> {
            FactionCard card = state.card(faction);
            if (card == null) {
                u.dismiss();
                return;
            }
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(Math.min(330, u.width - 12), 196), card.color());
            u.text(card.name() + " [" + card.tag() + "]", area.x(), area.y() + 1, area.w() - 20, u.look.heading);
            if (u.iconButton("sheet:close", new Rect(area.right() - 11, area.y() - 3, 15, 15), "close", u.t("action.close"), false, true)) {
                u.dismiss();
            }
            Rect left = u.look.section(u, area.inset(0, 20, 0, 50).left(104), u.t("settle.flag"), "");
            int size = Math.min(left.w() - 4, left.h() - 2);
            u.flag(card.texture(), left.center(size, size), true);
            Rect facts = u.look.section(u, area.inset(110, 20, 0, 50), u.t("sheet.details"), "");
            String motto = card.motto().isEmpty() ? u.t("sheet.no_motto") : card.motto();
            u.text(motto, facts.x(), facts.y(), facts.w(), u.look.muted);
            String[][] rows = {
                {u.t("fact.founder"), card.founder()},
                {u.t("fact.founded"), Letters.day(u, card.createdAt())},
                {u.t("fact.members"), Integer.toString(card.members())},
                {u.t("fact.land"), state.port.count("menu.chunks", card.land(), card.land())},
                {u.t("fact.wars"), u.t("fact.record", card.wins(), card.losses())}
            };
            for (int i = 0; i < rows.length && 14 + i * 13 < facts.h(); i++) {
                u.fact(new Rect(facts.x(), facts.y() + 14 + i * 13, facts.w(), 12), rows[i][0], rows[i][1]);
            }
            actions(u, state, card, area.base(42));
        });
    }

    private static void actions(Ui ui, ClientState state, FactionCard card, Rect area) {
        ToClient.Stance stance = state.stance(card.id());
        boolean diplomat = state.can(Permission.DIPLOMACY);
        ToServer.AllyAction action = switch (stance) {
            case NEUTRAL -> ToServer.AllyAction.OFFER;
            case SENT -> ToServer.AllyAction.WITHDRAW;
            case RECEIVED -> ToServer.AllyAction.ACCEPT;
            case ALLIED -> ToServer.AllyAction.END;
        };
        ToClient.WarView war = state.warWith(card.id());
        if (ui.button("sheet:alliance", area.top(19).column(0, 2, 4), ui.t(action == ToServer.AllyAction.ACCEPT ? "letter.accept.alliance" : "alliance." + action.name().toLowerCase(Locale.ROOT)),
            stance == ToClient.Stance.ALLIED ? Ui.Tone.QUIET : Ui.Tone.PRIMARY, diplomat && war == null)) {
            state.send(new ToServer.Alliance(card.id(), action));
        }
        if (ui.button("sheet:message", area.top(19).column(1, 2, 4), ui.t("sheet.message"), Ui.Tone.PLAIN,
            state.can(Permission.MESSAGES) && state.rules.letters.get())) {
            Letters.compose(ui, state, card.id(), "");
        }
        if (ui.button("sheet:war", area.base(19), ui.t(war == null ? "war.declare" : "war.already"), Ui.Tone.DANGER,
            war == null && stance != ToClient.Stance.ALLIED && state.can(Permission.SIEGE) && state.rules.wars.get())) {
            declare(ui, state, card.id());
        }
    }

    public static void declare(Ui ui, ClientState state, UUID target) {
        FactionCard card = state.card(target);
        if (card == null) {
            return;
        }
        var reason = new Field(War.REASON_LIMIT, "").lines();
        ui.open(u -> {
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(Math.min(320, u.width - 12), 212), 0x8C311D);
            u.text(u.t("war.declare_on", card.name()), area.x(), area.y() + 1, area.w(), u.look.heading);
            String detail = u.t(state.rules.approval.get() ? "war.declare_review" : "war.declare_detail");
            int y = u.paragraph(detail, area.x(), area.y() + 21, area.w(), u.look.muted) + 5;
            u.text(u.t("war.reason"), area.x(), y, u.look.text);
            u.textEnd(reason.get().length() + "/" + reason.limit, area.right(), y, u.look.muted);
            u.area("war:reason", new Rect(area.x(), y + 11, area.w(), area.bottom() - y - 38), reason, u.t("war.reason_hint"));
            Rect actions = area.base(19).end(Math.min(area.w(), 210));
            if (u.button("war:cancel", actions.column(0, 2, 4), u.t("action.cancel"), Ui.Tone.QUIET, true)) {
                u.dismiss();
            }
            if (u.button("war:declare", actions.column(1, 2, 4), u.t("war.declare"), Ui.Tone.DANGER,
                reason.get().strip().length() >= Math.max(1, state.rules.reasonMin.get()))) {
                state.send(new ToServer.DeclareWar(target, reason.get().replace('\n', ' ')));
                u.dismiss();
            }
        });
    }

    public static void choose(Ui ui, ClientState state, String title, Predicate<FactionCard> fits, Consumer<UUID> chosen) {
        var search = new Field(32, "");
        ui.open(u -> {
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(Math.min(280, u.width - 12), Math.min(220, u.height - 8)), 0x7C6A4C);
            u.text(title, area.x(), area.y() + 1, area.w() - 20, u.look.heading);
            if (u.iconButton("choose:close", new Rect(area.right() - 11, area.y() - 3, 15, 15), "close", u.t("action.close"), false, true)) {
                u.dismiss();
            }
            u.field("choose:search", new Rect(area.x(), area.y() + 21, area.w(), 17), search, u.t("alliances.search"), true);
            String wanted = search.get().toLowerCase(Locale.ROOT);
            var cards = state.cards().stream().filter(fits).filter(card -> card.name().toLowerCase(Locale.ROOT).contains(wanted)
                || card.tag().toLowerCase(Locale.ROOT).contains(wanted)).sorted(Comparator.comparing(FactionCard::name, String.CASE_INSENSITIVE_ORDER)).toList();
            Rect list = area.inset(0, 43, 0, 0);
            u.look.panel(u, list);
            Rect inner = list.inset(1);
            if (cards.isEmpty()) {
                u.paragraph(u.t("choose.empty"), inner.x() + 6, inner.y() + 6, inner.w() - 12, u.look.muted);
                return;
            }
            int offset = u.scrollArea("choose", inner, cards.size() * ROW);
            u.clip(inner);
            for (int i = 0; i < cards.size(); i++) {
                FactionCard card = cards.get(i);
                Rect row = new Rect(inner.x(), inner.y() + i * ROW - offset, Ui.across(inner, cards.size() * ROW), ROW);
                u.look.row(u, row, u.hover(row), false);
                u.flag(card.texture(), new Rect(row.x() + 5, row.y() + 3, 15, 15), false);
                u.text(card.name(), row.x() + 27, row.y() + 7, row.w() - 70, u.look.heading);
                u.textEnd("[" + card.tag() + "]", row.right() - 6, row.y() + 7, u.look.muted);
                if (u.pressed(row, 0)) {
                    u.sound();
                    u.dismiss();
                    chosen.accept(card.id());
                }
            }
            u.unclip();
        });
    }

    private FactionSheet() {}
}
