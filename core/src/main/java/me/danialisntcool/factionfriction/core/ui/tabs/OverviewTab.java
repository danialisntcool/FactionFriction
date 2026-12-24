package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Faction;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.ColorPicker;
import me.danialisntcool.factionfriction.core.ui.Dialogs;
import me.danialisntcool.factionfriction.core.ui.Field;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;

public final class OverviewTab implements Pane {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault());

    private final ClientState state;

    public OverviewTab(ClientState state) {
        this.state = state;
    }

    static String day(long millis) {
        return DAY.format(Instant.ofEpochMilli(millis));
    }

    @Override
    public void draw(Ui ui, Rect body) {
        FactionCard own = state.own();
        var self = state.self();
        ui.text(ui.t("overview.title"), body.x(), body.y() + 1, body.w() - 40, ui.look.heading);
        Rect area = body.inset(0, 18, 0, 24);
        boolean wide = area.w() >= 230;
        Rect left = wide ? area.column(0, 2, 16) : area.top(76);
        Rect right = wide ? area.column(1, 2, 16) : area.below(80);
        var online = self.members().stream().filter(member -> member.online()).toList();
        int y = left.y();
        y = meter(ui, left, y, ui.t("fact.members"), own.members(), state.rules.memberLimit.get());
        y = meter(ui, left, y, ui.t("fact.land"), self.claims(), self.claimLimit());
        y = meter(ui, left, y, ui.t("fact.loaded"), self.forced(), self.forceLimit());
        if (y + 30 <= area.bottom()) {
            ui.text(ui.t("fact.online"), left.x(), y, ui.look.muted);
            ui.textEnd(Integer.toString(online.size()), left.right(), y, ui.look.text);
            for (int i = 0; i < Math.min(online.size(), (left.w() + 4) / 20); i++) {
                Rect head = new Rect(left.x() + i * 20, y + 13, 16, 16);
                ui.g.head(online.get(i).account(), head.x(), head.y(), 16);
                var rank = state.rank(online.get(i).rank());
                ui.tip(head, online.get(i).name() + (rank == null ? "" : "\n" + rank.name));
            }
        }
        y = right.y();
        y = fact(ui, right, y, ui.t("fact.founder"), own.founder());
        y = fact(ui, right, y, ui.t("fact.founded"), day(own.createdAt()));
        y = fact(ui, right, y, ui.t("fact.sieges"), ui.t("fact.record", own.wins(), own.losses()));
        y = fact(ui, right, y, ui.t("fact.table"), own.table() == null ? ui.t("fact.none") : "X " + own.table().x() + "  Z " + own.table().z());
        if (self.shieldSeconds() > 0) {
            fact(ui, right, y, ui.t("fact.shield"), ui.t("fact.minutes", (self.shieldSeconds() + 59) / 60));
        }
        actions(ui, body.base(18), own);
    }

    private int meter(Ui ui, Rect area, int y, String label, int value, int limit) {
        if (y + 20 > area.bottom()) {
            return y;
        }
        ui.text(label, area.x(), y, ui.look.muted);
        ui.textEnd(value + "/" + limit, area.right(), y, ui.look.text);
        ui.meter(new Rect(area.x(), y + 11, area.w(), 4), value, limit, value >= limit ? ui.look.bad : ui.look.accent);
        return y + 25;
    }

    private int fact(Ui ui, Rect area, int y, String label, String value) {
        if (y + 9 > area.bottom()) {
            return y;
        }
        ui.text(label, area.x(), y, ui.look.muted);
        int room = area.w() - ui.g.textWidth(label) - 8;
        ui.textEnd(ui.fit(value, room), area.right(), y, ui.look.text);
        return y + 14;
    }

    private void actions(Ui ui, Rect area, FactionCard own) {
        boolean edit = state.can(Permission.EDIT_FACTION);
        boolean founder = state.rank() != null && state.rank().kind == me.danialisntcool.factionfriction.core.model.Rank.Kind.FOUNDER;
        if (ui.button("overview:edit", area.column(0, 3, 4), ui.t("overview.edit"), Ui.Tone.PRIMARY, edit)) {
            identity(ui, own);
        }
        if (ui.button("overview:flag", area.column(1, 3, 4), ui.t("overview.flag"), Ui.Tone.PLAIN, edit)) {
            MainView.editFlag(state, own, ui.viewOwner());
        }
        if (ui.button("overview:leave", area.column(2, 3, 4), ui.t(founder ? "overview.disband" : "overview.leave"), Ui.Tone.DANGER, true)) {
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
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(300, 172), color[0]);
            u.text(u.t("overview.edit"), area.x(), area.y() + 1, area.w(), u.look.heading);
            Rect left = area.inset(0, 18, 0, 24).left(152);
            u.text(u.t("found.name"), left.x(), left.y(), u.look.text);
            u.field("identity:name", new Rect(left.x(), left.y() + 11, left.w(), 16), name, own.name(), true);
            u.text(u.t("found.tag"), left.x(), left.y() + 33, u.look.text);
            u.field("identity:tag", new Rect(left.x(), left.y() + 44, left.w(), 16), tag, u.t("found.auto"), true);
            u.text(u.t("overview.motto"), left.x(), left.y() + 66, u.look.text);
            u.field("identity:motto", new Rect(left.x(), left.y() + 77, left.w(), 16), motto, u.t("overview.motto_hint"), true);
            color[0] = picker.draw(u, new Rect(area.x() + 164, area.y() + 18, area.w() - 164, 100), color[0], 60);
            Rect actions = area.base(18).end(150);
            if (u.button("identity:cancel", actions.column(0, 2, 4), u.t("action.cancel"))) {
                u.dismiss();
            }
            if (u.button("identity:save", actions.column(1, 2, 4), u.t("action.save"), Ui.Tone.PRIMARY, !name.get().isBlank())) {
                state.send(new ToServer.Edit(name.get(), tag.get(), motto.get(), color[0], new byte[0]));
                u.dismiss();
            }
        });
    }
}
