package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.ColorPicker;
import me.danialisntcool.factionfriction.core.ui.Dialogs;
import me.danialisntcool.factionfriction.core.ui.Field;
import me.danialisntcool.factionfriction.core.ui.Letters;
import me.danialisntcool.factionfriction.core.ui.Look;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

public final class OverviewTab implements Pane {
    private static final int LINE = 14;
    private static final int LETTER = 24;
    private static final int PERSON = 20;

    private final ClientState state;
    private final MainView menu;

    public OverviewTab(ClientState state, MainView menu) {
        this.state = state;
        this.menu = menu;
    }

    @Override
    public void draw(Ui ui, Rect body) {
        FactionCard own = state.own();
        Rect area = body.inset(0, 0, 0, 19 + Look.GAP);
        int first = Math.min(area.h() / 2, Look.HEADER + 12 + LINE * 6);
        Rect upper = area.top(first);
        Rect lower = area.below(first + Look.GAP);
        limits(ui, upper.column(0, 2, Look.GAP), own);
        facts(ui, upper.column(1, 2, Look.GAP), own);
        online(ui, lower.column(0, 2, Look.GAP));
        letters(ui, lower.column(1, 2, Look.GAP));
        actions(ui, body.base(19), own);
    }

    private void limits(Ui ui, Rect area, FactionCard own) {
        var self = state.self();
        Rect inner = ui.look.section(ui, area, ui.t("overview.limits"), "");
        int step = Math.max(17, Math.min(28, (inner.h() + 4) / 3));
        meter(ui, inner.row(0, step, 0), ui.t("fact.members"), own.members(), state.rules.memberLimit.get());
        meter(ui, inner.row(1, step, 0), ui.t("fact.land"), self.claims(), self.claimLimit());
        meter(ui, inner.row(2, step, 0), ui.t("fact.loaded"), self.forced(), self.forceLimit());
    }

    private static void meter(Ui ui, Rect area, String label, int value, int limit) {
        ui.text(label, area.x(), area.y(), area.w() - 60, ui.look.text);
        ui.textEnd(value + " / " + limit, area.right(), area.y(), ui.look.heading);
        ui.meter(new Rect(area.x(), area.y() + 11, area.w(), 4), value, limit, value >= limit ? ui.look.bad : ui.look.accent);
    }

    private void facts(Ui ui, Rect area, FactionCard own) {
        var self = state.self();
        Rect inner = ui.look.section(ui, area, ui.t("overview.about"), "");
        String[][] rows = {
            {ui.t("fact.founder"), own.founder()},
            {ui.t("fact.founded"), Letters.day(ui, own.createdAt())},
            {ui.t("fact.wars"), ui.t("fact.record", own.wins(), own.losses())},
            {ui.t("fact.table"), own.table() == null ? ui.t("fact.none") : "X " + own.table().x() + "  Z " + own.table().z()},
            {ui.t("fact.shield"), self.shieldSeconds() > 0 ? ui.t("fact.minutes", (self.shieldSeconds() + 59) / 60) : ui.t("fact.no_shield")},
            {ui.t("fact.motto"), own.motto().isEmpty() ? ui.t("fact.none_set") : own.motto()}
        };
        for (int i = 0; i < rows.length && i * LINE + 9 <= inner.h(); i++) {
            ui.fact(inner.row(i, 12, LINE - 12), rows[i][0], rows[i][1]);
        }
    }

    private void online(Ui ui, Rect area) {
        var online = state.self().members().stream().filter(ToClient.MemberView::online).toList();
        Rect inner = ui.look.section(ui, area, ui.t("fact.online"), online.size() + " / " + state.self().members().size());
        int rows = Math.max(1, (inner.h() + 3) / PERSON);
        boolean crowded = online.size() > rows;
        for (int i = 0; i < Math.min(online.size(), rows); i++) {
            Rect row = inner.inset(-6, -3, -6, 0).row(i, PERSON, 0);
            if (crowded && i == rows - 1) {
                ui.text(ui.t("overview.more_online", online.size() - i), row.x() + 6, row.y() + 6, row.w() - 12, ui.look.muted);
                break;
            }
            ui.look.row(ui, row, false, false);
            ui.g.head(online.get(i).account(), row.x() + 6, row.y() + 3, 13);
            Rank rank = state.rank(online.get(i).rank());
            String title = rank == null ? "" : state.rankName(rank.name);
            ui.textEnd(title, row.right() - 6, row.y() + 6, ui.look.muted);
            ui.text(online.get(i).name(), row.x() + 25, row.y() + 6, row.w() - 36 - ui.g.textWidth(title), ui.look.heading);
        }
    }
    private void letters(Ui ui, Rect area) {
        var letters = state.letters();
        int unread = state.unread();
        Rect inner = ui.look.section(ui, area, ui.t("overview.latest"), unread == 0 ? "" : ui.t("overview.unread", unread));
        if (letters.isEmpty()) {
            ui.paragraph(ui.t("inbox.empty"), inner.x(), inner.y(), inner.w(), ui.look.muted);
            return;
        }
        for (int i = 0; i < letters.size() && (i + 1) * LETTER <= inner.h() + 4; i++) {
            ToClient.LetterView letter = letters.get(i);
            Rect row = inner.inset(-6, -4, -6, 0).row(i, LETTER, 0);
            ui.look.row(ui, row, ui.hover(row), false);
            ui.look.seal(ui, row.x() + 6, row.y() + 5, Letters.color(state, letter));
            ui.text(Letters.title(ui, letter), row.x() + 24, row.y() + 4, row.w() - 30, letter.read() ? ui.look.text : ui.look.heading);
            ui.text(Letters.sender(ui, letter), row.x() + 24, row.y() + 14, row.w() - 100, ui.look.muted);
            ui.textEnd(Letters.ago(ui, letter.sentAt()), row.right() - 6, row.y() + 14, ui.look.muted);
            if (ui.pressed(row, 0)) {
                ui.sound();
                menu.show(MainView.Tab.INBOX);
            }
        }
    }

    private void actions(Ui ui, Rect area, FactionCard own) {
        boolean edit = state.can(Permission.EDIT_FACTION);
        boolean founder = state.rank() != null && state.rank().kind == Rank.Kind.FOUNDER;
        if (ui.button("overview:edit", area.column(0, 3, Look.GAP), ui.t("overview.edit"), Ui.Tone.PRIMARY, edit)) {
            identity(ui, own);
        }
        if (ui.button("overview:flag", area.column(1, 3, Look.GAP), ui.t("overview.flag"), Ui.Tone.PLAIN, edit)) {
            MainView.editFlag(state, own, ui.viewOwner());
        }
        if (ui.button("overview:leave", area.column(2, 3, Look.GAP), ui.t(founder ? "overview.disband" : "overview.leave"), Ui.Tone.DANGER, true)) {
            if (founder) {
                Dialogs.type(ui, ui.t("disband.title"), ui.t("disband.detail"), own.name(), ui.t("overview.disband"), own.color(),
                    () -> state.send(new ToServer.Disband(own.name())));
            } else {
                Dialogs.confirm(ui, ui.t("leave.title", own.name()), ui.t("leave.detail"), ui.t("overview.leave"), true, own.color(),
                    () -> state.send(new ToServer.Leave()));
            }
        }
    }

    private void identity(Ui ui, FactionCard own) {
        var name = new Field(state.rules.nameMax.get(), own.name());
        var tag = new Field(state.rules.tagMax.get(), own.tag(), Character::isLetterOrDigit);
        var motto = new Field(Faction.MOTTO_LIMIT, own.motto());
        int[] color = {own.color()};
        var picker = new ColorPicker("identity");
        ui.open(u -> {
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(326, 188), color[0]);
            u.text(u.t("overview.edit"), area.x(), area.y() + 1, area.w(), u.look.heading);
            Rect left = area.inset(0, 22, 0, 24).left(148);
            u.text(u.t("settle.name"), left.x(), left.y(), u.look.text);
            u.field("identity:name", new Rect(left.x(), left.y() + 11, left.w(), 17), name, own.name(), true);
            u.text(u.t("settle.tag"), left.x(), left.y() + 35, u.look.text);
            u.field("identity:tag", new Rect(left.x(), left.y() + 46, left.w(), 17), tag, u.t("settle.auto"), true);
            u.text(u.t("fact.motto"), left.x(), left.y() + 70, u.look.text);
            u.field("identity:motto", new Rect(left.x(), left.y() + 81, left.w(), 17), motto, u.t("overview.motto_hint"), true);
            color[0] = picker.draw(u, new Rect(area.x() + 160, area.y() + 23, area.w() - 160, 100), color[0], 64);
            Rect actions = area.base(19).end(180);
            if (u.button("identity:cancel", actions.column(0, 2, 4), u.t("action.cancel"), Ui.Tone.QUIET, true)) {
                u.dismiss();
            }
            if (u.button("identity:save", actions.column(1, 2, 4), u.t("action.save"), Ui.Tone.PRIMARY, !name.get().isBlank())) {
                state.send(new ToServer.Edit(name.get(), tag.get(), motto.get(), color[0], new byte[0]));
                u.dismiss();
            }
        });
    }
}
