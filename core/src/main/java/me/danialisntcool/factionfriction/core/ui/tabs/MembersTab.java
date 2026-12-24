package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.Dialogs;
import me.danialisntcool.factionfriction.core.ui.Field;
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
        ui.text(ui.t("members.title"), body.x(), body.y() + 1, body.w() - 40, ui.look.heading);
        int top = 18;
        if (state.can(Permission.INVITE)) {
            top += invite(ui, body.below(18));
        }
        Rect list = body.below(top);
        var members = state.self().members().stream().sorted(Comparator
            .comparing((ToClient.MemberView member) -> !member.online())
            .thenComparing(member -> -weight(member)).thenComparing(ToClient.MemberView::name, String.CASE_INSENSITIVE_ORDER)).toList();
        int offset = ui.scrollArea("members", list, members.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < members.size(); i++) {
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, list.w() - 6, ROW);
            if (row.bottom() >= list.y() && row.y() <= list.bottom()) {
                member(ui, row, members.get(i));
            }
        }
        ui.unclip();
    }

    private int weight(ToClient.MemberView member) {
        Rank rank = state.rank(member.rank());
        return rank == null ? 0 : rank.weight;
    }

    private int invite(Ui ui, Rect area) {
        ui.field("invite", new Rect(area.x(), area.y(), area.w() - 66, 18), guest, ui.t("members.invite_hint"), true);
        if (ui.button("invite:send", new Rect(area.right() - 62, area.y(), 62, 18), ui.t("members.invite"), Ui.Tone.PRIMARY, !guest.get().isBlank())) {
            state.send(new ToServer.Invite(guest.get()));
            guest.set("");
        }
        String typed = guest.get().toLowerCase(Locale.ROOT);
        List<String> names = state.port.onlineNames().stream()
            .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(typed) && !name.equalsIgnoreCase(typed))
            .filter(name -> state.self().members().stream().noneMatch(member -> member.name().equalsIgnoreCase(name))).limit(6).toList();
        if (names.isEmpty()) {
            return 24;
        }
        int x = area.x();
        for (String name : names) {
            int width = ui.g.textWidth(name) + 10;
            if (x + width > area.right()) {
                break;
            }
            if (ui.button("invite:" + name, new Rect(x, area.y() + 21, width, 14), name, Ui.Tone.QUIET, true)) {
                guest.set(name);
            }
            x += width + 3;
        }
        return 41;
    }

    private void member(Ui ui, Rect row, ToClient.MemberView member) {
        boolean self = member.persona().equals(state.self().persona());
        boolean manage = !self && weight(member) < ownWeight()
            && (state.can(Permission.KICK) || state.can(Permission.ASSIGN_RANKS));
        ui.look.row(ui, row, manage && ui.hover(row), false);
        ui.g.head(member.account(), row.x() + 4, row.y() + 4, 12);
        Rank rank = state.rank(member.rank());
        String presence = member.online() ? ui.t("members.online") : ui.t("members.seen", OverviewTab.day(member.lastSeen()));
        int presenceWidth = Math.min(ui.g.textWidth(presence), row.w() / 3);
        ui.textEnd(ui.fit(presence, presenceWidth), row.right() - 5, row.y() + 6, member.online() ? ui.look.good : ui.look.muted);
        int rankX = row.x() + 22 + (row.w() - 30 - presenceWidth) / 2;
        ui.text(member.name(), row.x() + 22, row.y() + 6, rankX - row.x() - 28, ui.look.heading);
        if (rank != null) {
            ui.g.fill(rankX, row.y() + 7, 5, 5, 0xFF000000 | rank.color);
            ui.text(rank.name, rankX + 9, row.y() + 6, row.right() - presenceWidth - rankX - 18, ui.look.text);
        }
        if (manage && ui.pressed(row, 0)) {
            ui.sound();
            sheet(ui, member);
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
                u.text(rank.name(), row.x() + 15, row.y() + 5, row.w() - 20, current ? u.look.heading : u.look.text);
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
