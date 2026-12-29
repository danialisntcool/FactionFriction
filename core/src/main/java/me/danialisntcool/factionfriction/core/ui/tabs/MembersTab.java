package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.Dialogs;
import me.danialisntcool.factionfriction.core.ui.Field;
import me.danialisntcool.factionfriction.core.ui.Letters;
import me.danialisntcool.factionfriction.core.ui.Look;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MembersTab implements Pane {
    private static final int ROW = 20;

    private final ClientState state;
    private final Field guest = new Field(16, "");

    public MembersTab(ClientState state) {
        this.state = state;
    }

    @Override
    public void draw(Ui ui, Rect body) {
        var members = state.self().members().stream().sorted(Comparator
            .comparing((ToClient.MemberView member) -> !member.online())
            .thenComparing(member -> -weight(member)).thenComparing(ToClient.MemberView::name, String.CASE_INSENSITIVE_ORDER)).toList();
        boolean may = state.can(Permission.INVITE);
        boolean rally = state.rules.rally.get();
        int footer = may || rally ? 27 : 1;
        ui.look.section(ui, body, ui.t("members.title"), ui.t("members.count", members.stream().filter(ToClient.MemberView::online).count(), members.size()));
        Rect head = body.inset(1, Look.HEADER + 1, 1, 0).top(14);
        ui.look.columns(ui, head);
        ui.text(ui.t("members.name"), head.x() + 25, head.y() + 3, ui.look.muted);
        ui.text(ui.t("members.rank"), rankX(head), head.y() + 3, ui.look.muted);
        ui.textEnd(ui.t("members.status"), head.right() - 10, head.y() + 3, ui.look.muted);
        Rect list = body.inset(1, Look.HEADER + 15, 1, footer);
        int offset = ui.scrollArea("members", list, members.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < members.size(); i++) {
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, Ui.across(list, members.size() * ROW), ROW);
            if (row.bottom() >= list.y() && row.y() <= list.bottom()) {
                member(ui, row, members.get(i));
            }
        }
        ui.unclip();
        if (may || rally) {
            Rect bar = ui.look.bar(ui, body, 26);
            int width = ui.g.textWidth(ui.t("members.rally")) + 18;
            if (rally && ui.button("members:rally", new Rect(bar.right() - width, bar.y(), width, 18), ui.t("members.rally"), Ui.Tone.PLAIN,
                members.stream().filter(ToClient.MemberView::online).count() > 1)) {
                state.send(new ToServer.Rally());
            }
            if (may) {
                invite(ui, rally ? bar.inset(0, 0, width + 6, 0) : bar);
            }
        }
    }

    private static int rankX(Rect row) {
        return row.x() + row.w() * 45 / 100;
    }

    private int weight(ToClient.MemberView member) {
        Rank rank = state.rank(member.rank());
        return rank == null ? 0 : rank.weight;
    }

    private void invite(Ui ui, Rect area) {
        int button = ui.g.textWidth(ui.t("members.invite")) + 18;
        Rect field = new Rect(area.x(), area.y(), Math.min(150, area.w() - button - 4), 18);
        ui.field("invite", field, guest, ui.t("members.invite_hint"), true);
        if (ui.button("invite:send", new Rect(field.right() + 4, area.y(), button, 18), ui.t("members.invite"), Ui.Tone.PRIMARY, !guest.get().isBlank())) {
            state.send(new ToServer.Invite(guest.get()));
            guest.set("");
        }
        String typed = guest.get().toLowerCase(Locale.ROOT);
        List<String> names = state.port.onlineNames().stream()
            .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(typed) && !name.equalsIgnoreCase(typed))
            .filter(name -> state.self().members().stream().noneMatch(member -> member.name().equalsIgnoreCase(name))).toList();
        int x = field.right() + button + 12;
        for (String name : names) {
            int width = ui.g.textWidth(name) + 10;
            if (x + width > area.right()) {
                break;
            }
            if (ui.button("invite:" + name, new Rect(x, area.y() + 1, width, 16), name, Ui.Tone.QUIET, true)) {
                guest.set(name);
            }
            x += width + 3;
        }
    }

    private void member(Ui ui, Rect row, ToClient.MemberView member) {
        boolean self = member.persona().equals(state.self().persona());
        boolean manage = !self && weight(member) < ownWeight()
            && (state.can(Permission.KICK) || state.can(Permission.ASSIGN_RANKS));
        ui.look.row(ui, row, manage && ui.hover(row), false);
        ui.g.head(member.account(), row.x() + 7, row.y() + 4, 12);
        Rank rank = state.rank(member.rank());
        String presence = member.online() ? ui.t("members.online") : Letters.ago(ui, member.lastSeen());
        ui.textEnd(presence, row.right() - 6, row.y() + 6, member.online() ? ui.look.good : ui.look.muted);
        int rankX = rankX(row);
        ui.text(member.name(), row.x() + 25, row.y() + 6, rankX - row.x() - 31, ui.look.heading);
        if (rank != null) {
            ui.g.fill(rankX, row.y() + 7, 5, 5, 0xFF000000 | rank.color);
            ui.text(state.rankName(rank.name), rankX + 9, row.y() + 6, row.right() - 18 - ui.g.textWidth(presence) - rankX, ui.look.text);
        }
        if (manage) {
            ui.tip(row, ui.t("members.manage", member.name()));
            if (ui.pressed(row, 0)) {
                ui.sound();
                sheet(ui, member);
            }
        }
    }
    private int ownWeight() {
        Rank rank = state.rank();
        return rank == null ? 0 : rank.weight;
    }

    private void sheet(Ui ui, ToClient.MemberView member) {
        int faction = state.own().color();
        ui.open(u -> {
            var ranks = state.self().ranks().stream().filter(rank -> rank.kind() != Rank.Kind.FOUNDER && rank.weight() < ownWeight()).toList();
            boolean founder = state.rank() != null && state.rank().kind == Rank.Kind.FOUNDER;
            boolean assign = state.can(Permission.ASSIGN_RANKS);
            int shown = assign ? Math.min(6, ranks.size()) : 0;
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(220, 64 + shown * 18 + (founder ? 22 : 0)), faction);
            u.g.head(member.account(), area.x(), area.y(), 16);
            u.text(member.name(), area.x() + 22, area.y() + 4, area.w() - 40, u.look.heading);
            Rect list = area.below(22).top(shown * 18);
            int offset = u.scrollArea("sheet", list, assign ? ranks.size() * 18 : 0);
            u.clip(list);
            for (int i = 0; i < ranks.size() && assign; i++) {
                var rank = ranks.get(i);
                Rect row = new Rect(list.x(), list.y() + i * 18 - offset, list.w() - 6, 18);
                boolean current = rank.id().equals(member.rank());
                u.look.row(u, row, u.hover(row), current);
                u.g.fill(row.x() + 5, row.y() + 6, 5, 5, 0xFF000000 | rank.color());
                u.text(state.rankName(rank.name()), row.x() + 15, row.y() + 5, row.w() - 20, current ? u.look.heading : u.look.text);
                if (!current && u.pressed(row, 0)) {
                    u.sound();
                    state.send(new ToServer.AssignRank(member.persona(), rank.id()));
                    u.dismiss();
                }
            }
            u.unclip();
            if (founder && u.button("sheet:transfer", area.base(40).top(18), u.t("members.transfer"))) {
                Dialogs.confirm(u, u.t("members.transfer"), u.t("members.transfer_detail", member.name()), u.t("members.transfer_yes"), true, faction,
                    () -> state.send(new ToServer.Transfer(member.persona())));
            }
            Rect actions = area.base(18);
            if (u.button("sheet:close", actions.column(0, 2, 4), u.t("action.close"))) {
                u.dismiss();
            }
            if (u.button("sheet:kick", actions.column(1, 2, 4), u.t("members.kick"), Ui.Tone.DANGER, state.can(Permission.KICK))) {
                Dialogs.confirm(u, u.t("members.kick"), u.t("members.kick_detail", member.name()), u.t("members.kick"), true, faction,
                    () -> state.send(new ToServer.Kick(member.persona())));
            }
        });
    }
}
