package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.model.Rank;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.ColorPicker;
import me.danialisntcool.factionfriction.core.ui.Field;
import me.danialisntcool.factionfriction.core.ui.Icons;
import me.danialisntcool.factionfriction.core.ui.Look;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

import java.util.UUID;

public final class RanksTab implements Pane {
    private static final int ROW = 18;

    private final ClientState state;
    private final Field name = new Field(Rank.NAME_LIMIT, "");
    private UUID chosen;
    private boolean creating;
    private ToClient.RankView loaded;
    private int color;
    private int weight;
    private int permissions;

    public RanksTab(ClientState state) {
        this.state = state;
    }

    private void load(ToClient.RankView rank) {
        loaded = rank;
        chosen = rank.id();
        creating = false;
        name.set(rank.name());
        color = rank.color();
        weight = rank.weight();
        permissions = rank.permissions();
    }

    @Override
    public void draw(Ui ui, Rect body) {
        var ranks = state.self().ranks();
        if (ranks.isEmpty()) {
            return;
        }
        if (!creating) {
            var current = ranks.stream().filter(rank -> rank.id().equals(chosen)).findFirst().orElse(ranks.get(ranks.size() - 1));
            if (!current.equals(loaded)) {
                load(current);
            }
        }
        int side = Math.min(128, body.w() * 2 / 5);
        list(ui, body.left(side));
        details(ui, body.after(side + Look.GAP));
    }

    private void list(Ui ui, Rect area) {
        var ranks = state.self().ranks();
        boolean may = state.can(Permission.EDIT_RANKS);
        long custom = ranks.stream().filter(rank -> rank.kind() == Rank.Kind.CUSTOM).count();
        ui.look.section(ui, area, ui.t("ranks.title"), ranks.size() + "");
        Rect list = area.inset(1, Look.HEADER + 1, 1, 26);
        int offset = ui.scrollArea("ranks", list, ranks.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < ranks.size(); i++) {
            var rank = ranks.get(i);
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, Ui.across(list, ranks.size() * ROW), ROW);
            boolean active = !creating && rank.id().equals(chosen);
            ui.look.row(ui, row, ui.hover(row), active);
            ui.g.fill(row.x() + 7, row.y() + 6, 5, 5, 0xFF000000 | rank.color());
            boolean locked = !rank.kind().editable();
            ui.text(state.rankName(rank.name()), row.x() + 17, row.y() + 5, row.w() - (locked ? 34 : 21), active ? ui.look.heading : ui.look.text);
            if (locked) {
                Icons.draw(ui.g, "lock", row.right() - 13, row.y() + 4, ui.look.muted);
                ui.tip(row, ui.t("ranks.locked"));
            }
            if (ui.pressed(row, 0)) {
                load(rank);
                ui.sound();
            }
        }
        ui.unclip();
        if (ui.button("ranks:new", ui.look.bar(ui, area, 26), ui.t("ranks.new"), Ui.Tone.PLAIN, may && custom < state.rules.customRanks.get())) {
            creating = true;
            name.set("");
            color = Rank.Kind.CUSTOM.color;
            weight = Rank.Kind.CUSTOM.weight;
            permissions = Rank.Kind.CUSTOM.permissions;
        }
    }

    private void details(Ui ui, Rect panel) {
        Rank own = state.rank();
        Rank.Kind kind = creating ? Rank.Kind.CUSTOM : loaded.kind();
        Rect area = ui.look.section(ui, panel, creating ? ui.t("ranks.new") : state.rankName(loaded.name()), kind.editable() ? "" : ui.t("ranks.locked_short"));
        boolean editable = kind.editable() && state.can(Permission.EDIT_RANKS) && own != null && (creating || loaded.weight() < own.weight);
        ui.field("rank:name", new Rect(area.x(), area.y(), area.w() - 22, 18), name, ui.t("ranks.name"), editable);
        Rect swatch = new Rect(area.right() - 18, area.y(), 18, 18);
        ui.g.fill(swatch.x(), swatch.y(), 18, 18, 0xFF000000 | color);
        ui.look.outline(ui, swatch, ui.look.line);
        if (editable && ui.pressed(swatch, 0)) {
            ColorPicker.open(ui, ui.t("ranks.color"), color, state.own().color(), picked -> color = picked);
        }
        int y = area.y() + 23;
        if (kind == Rank.Kind.CUSTOM) {
            int ceiling = own == null ? Rank.CUSTOM_CEILING : Math.max(Rank.CUSTOM_FLOOR, Math.min(Rank.CUSTOM_CEILING, own.weight - 1));
            double next = ui.slider("rank:weight", new Rect(area.x(), y, area.w(), 14), weight, Rank.CUSTOM_FLOOR, ceiling, 1,
                ui.t("ranks.weight", weight));
            weight = editable ? (int) next : weight;
            ui.tip(new Rect(area.x(), y, area.w(), 14), ui.t("ranks.weight_detail"));
            y += 19;
        }
        Permission[] all = Permission.values();
        Rect list = new Rect(area.x(), y, area.w(), area.bottom() - y - (kind.editable() ? 25 : 0));
        int columns = area.w() >= 200 ? 2 : 1;
        int rows = (all.length + columns - 1) / columns;
        int offset = ui.scrollArea("permissions", list, rows * 15);
        ui.clip(list);
        for (int i = 0; i < all.length; i++) {
            Rect cell = new Rect(list.x() + i / rows * ((list.w() - 6) / columns), list.y() + i % rows * 15 - offset, (list.w() - 6) / columns - 4, 14);
            boolean may = editable && own.has(all[i]);
            if (ui.toggle("permission:" + i, cell, ui.t("permission." + all[i].key()), (permissions & all[i].bit()) != 0, may)) {
                permissions ^= all[i].bit();
            }
            ui.tip(cell, ui.t("permission." + all[i].key()) + "\n" + ui.t("permission." + all[i].key() + ".detail"));
        }
        ui.unclip();
        if (!kind.editable()) {
            return;
        }
        boolean changed = creating || !name.get().equals(loaded.name()) || color != loaded.color() || weight != loaded.weight()
            || permissions != loaded.permissions();
        Rect actions = ui.look.bar(ui, panel, 26);
        boolean single = !creating && !kind.removable();
        if (ui.button("rank:save", single ? actions.end(actions.w() / 2) : actions.column(0, 2, 4), ui.t(creating ? "ranks.create" : "action.save"), Ui.Tone.PRIMARY,
            editable && changed && !name.get().isBlank())) {
            state.send(new ToServer.SaveRank(creating ? null : loaded.id(), name.get(), color, weight, permissions));
            creating = false;
        }
        if (creating) {
            if (ui.button("rank:cancel", actions.column(1, 2, 4), ui.t("action.cancel"))) {
                creating = false;
                loaded = null;
            }
        } else if (kind.removable() && ui.button("rank:delete", actions.column(1, 2, 4), ui.t("action.delete"), Ui.Tone.DANGER, editable)) {
            state.send(new ToServer.DeleteRank(loaded.id()));
            chosen = null;
        }
    }
}
