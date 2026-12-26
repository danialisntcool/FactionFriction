package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.net.ToServer.AdminAction;
import me.danialisntcool.factionfriction.core.war.War;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class AdminView extends View {
    private enum Page {
        WARS("war"), FACTIONS("people"), LAND("map"), MESSAGES("mail"), RULES("gear");

        final String icon;

        Page(String icon) {
            this.icon = icon;
        }

        String key() {
            return "admin." + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final int COLOR = 0xC79A48;
    private static final int ROW = 27;
    private static final int CREST = 58;

    private final ClientState state;
    private final OptionsPane rules;
    private final MapPane map;
    private final Field search = new Field(32, "");
    private final Field title = new Field(Letter.TITLE_LIMIT, "");
    private final Field text = new Field(Letter.TEXT_LIMIT, "").lines();
    private final Field bonus = new Field(7, "0", c -> c >= '0' && c <= '9' || c == '-');
    private final Field shield = new Field(6, "0", c -> c >= '0' && c <= '9');
    private Page page = Page.WARS;
    private UUID chosen;
    private ToClient.Dossier loaded;

    public AdminView(ClientState state) {
        this.state = state;
        this.rules = new OptionsPane(state, false);
        this.map = new MapPane(state, true);
    }

    public AdminView(ClientState state, String page, UUID chosen) {
        this(state);
        this.page = Page.valueOf(page);
        this.chosen = chosen;
    }

    private void send(AdminAction action, UUID subject) {
        state.send(ToServer.Admin.of(action, subject));
    }

    @Override
    public void draw(Ui ui) {
        Page[] pages = Page.values();
        Look.Frame frame = ui.look.frame(ui.width, ui.height, pages.length, 1, CREST);
        ui.look.backdrop(ui, frame, COLOR);
        Rect crest = frame.crest();
        if (frame.labels()) {
            int middle = crest.x() + crest.w() / 2;
            String title = ui.t("admin.title");
            float scale = Math.min(1.25f, (crest.w() - 8f) / ui.g.textWidth(title));
            ui.g.scaledText(title, middle - ui.g.textWidth(title) * scale / 2, crest.y() + 12, scale, ui.look.cream, false);
            ui.textCenter(state.port.count("admin.count", state.cards().size(), state.cards().size()), new Rect(crest.x() + 4, crest.y() + 29, crest.w() - 8, 9), ui.look.creamMuted);
            Rect bypass = frame.foot().inset(8, 5, 8, 4);
            if (frame.foot().h() > 0) {
                if (ui.button("admin:bypass", bypass, ui.t(state.bypass() ? "admin.bypass_on" : "admin.bypass_off"), state.bypass() ? Ui.Tone.DANGER : Ui.Tone.PLAIN, state.operator())) {
                    send(AdminAction.BYPASS, null);
                }
                ui.tip(bypass, ui.t("admin.bypass_detail"));
            }
        } else {
            Icons.draw(ui.g, "crown", crest.x() + crest.w() / 2 - 4, crest.y() + 10, ui.look.cream);
        }
        long waiting = state.wars().stream().filter(war -> war.stage() == War.Stage.REVIEW).count();
        for (int i = 0; i < pages.length; i++) {
            Rect area = frame.entry(i, 0);
            ui.look.tab(ui, area, pages[i].icon, ui.t(pages[i].key()), pages[i] == page, ui.hover(area),
                pages[i] == Page.WARS ? (int) waiting : 0, COLOR, frame.labels());
            if (!frame.labels()) {
                ui.tip(area, ui.t(pages[i].key()));
            }
            if (ui.pressed(area, 0) && pages[i] != page) {
                page = pages[i];
                ui.sound();
            }
        }
        MainView.title(ui, frame, ui.t(page.key()), ui.t(page.key() + ".detail"));
        Rect body = frame.body();
        if (!state.operator()) {
            ui.paragraph(ui.t("notice.operator_only"), body.x(), body.y(), body.w(), ui.look.bad);
            return;
        }
        switch (page) {
            case WARS -> wars(ui, body);
            case FACTIONS -> factions(ui, body);
            case LAND -> map.draw(ui, body);
            case MESSAGES -> broadcast(ui, body);
            case RULES -> rules.draw(ui, body, true);
        }
    }

    private void wars(Ui ui, Rect body) {
        var review = state.wars().stream().filter(war -> war.stage() == War.Stage.REVIEW).toList();
        var active = state.wars().stream().filter(war -> war.stage() == War.Stage.ACTIVE).toList();
        int first = (body.h() - Look.GAP) / 2;
        warList(ui, body.top(first), review, "admin.review", state.rules.approval.get() ? "admin.no_review" : "admin.review_disabled", true);
        warList(ui, body.below(first + Look.GAP), active, "admin.active", "admin.no_active", false);
    }

    private void warList(Ui ui, Rect area, List<ToClient.WarView> wars, String heading, String empty, boolean review) {
        ui.look.section(ui, area, ui.t(heading), Integer.toString(wars.size()));
        Rect list = area.inset(1, Look.HEADER + 1, 1, 1);
        if (wars.isEmpty()) {
            ui.paragraph(ui.t(empty), list.x() + 6, list.y() + 6, list.w() - 12, ui.look.muted);
            return;
        }
        int offset = ui.scrollArea(heading, list, wars.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < wars.size(); i++) {
            ToClient.WarView war = wars.get(i);
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, Ui.across(list, wars.size() * ROW), ROW);
            FactionCard attacker = state.card(war.attacker());
            FactionCard defender = state.card(war.defender());
            if (attacker == null || defender == null) {
                continue;
            }
            ui.look.row(ui, row, ui.hover(row), false);
            ui.flag(attacker.texture(), new Rect(row.x() + 5, row.y() + 5, 16, 16), false);
            ui.flag(defender.texture(), new Rect(row.x() + 23, row.y() + 5, 16, 16), false);
            int right = row.right() - 5;
            if (review) {
                right = ui.choice("deny:" + war.id(), right, row.y() + 5, ui.t("admin.deny"), Ui.Tone.QUIET, true, () -> send(AdminAction.DENY_WAR, war.id()));
                right = ui.choice("approve:" + war.id(), right, row.y() + 5, ui.t("admin.approve"), Ui.Tone.PRIMARY, true, () -> send(AdminAction.APPROVE_WAR, war.id()));
            } else {
                right = ui.choice("end:" + war.id(), right, row.y() + 5, ui.t("admin.end_war"), Ui.Tone.DANGER, true, () -> Dialogs.confirm(ui,
                    ui.t("admin.end_war"), ui.t("admin.end_war_detail", attacker.name(), defender.name()), ui.t("admin.end_war"), true, COLOR,
                    () -> send(AdminAction.END_WAR, war.id())));
                var siege = state.sieges().stream().filter(view -> view.war().equals(war.id())).findFirst().orElse(null);
                if (siege != null) {
                    right = ui.choice("siege:" + war.id(), right, row.y() + 5, ui.t("admin.end_siege"), Ui.Tone.QUIET, true, () -> send(AdminAction.END_SIEGE, siege.id()));
                }
            }
            ui.text(ui.t("war.title", attacker.name(), defender.name()), row.x() + 45, row.y() + 5, right - row.x() - 50, ui.look.heading);
            ui.text(war.reason(), row.x() + 45, row.y() + 15, right - row.x() - 50, ui.look.muted);
            ui.tip(new Rect(row.x(), row.y(), right - row.x(), row.h()), ui.t("war.by", war.author()) + "\n" + String.join("\n", ui.wrap(war.reason(), 200)));
        }
        ui.unclip();
    }

    private void factions(Ui ui, Rect body) {
        int side = Math.min(140, body.w() * 2 / 5);
        Rect left = body.left(side);
        ui.field("admin:search", left.top(18), search, ui.t("alliances.search"), true);
        String wanted = search.get().toLowerCase(Locale.ROOT);
        var cards = state.cards().stream().filter(card -> card.name().toLowerCase(Locale.ROOT).contains(wanted) || card.tag().toLowerCase(Locale.ROOT).contains(wanted))
            .sorted(Comparator.comparing(FactionCard::name, String.CASE_INSENSITIVE_ORDER)).toList();
        Rect panel = left.below(18 + Look.GAP);
        ui.look.section(ui, panel, ui.t("admin.factions"), Integer.toString(cards.size()));
        Rect list = panel.inset(1, Look.HEADER + 1, 1, 1);
        int offset = ui.scrollArea("admin:factions", list, cards.size() * 22);
        ui.clip(list);
        for (int i = 0; i < cards.size(); i++) {
            FactionCard card = cards.get(i);
            Rect row = new Rect(list.x(), list.y() + i * 22 - offset, Ui.across(list, cards.size() * 22), 22);
            ui.look.row(ui, row, ui.hover(row), card.id().equals(chosen));
            ui.flag(card.texture(), new Rect(row.x() + 4, row.y() + 3, 15, 15), false);
            ui.text(card.name(), row.x() + 24, row.y() + 7, row.w() - 28, ui.look.heading);
            if (ui.pressed(row, 0)) {
                ui.sound();
                chosen = card.id();
                send(AdminAction.INSPECT, chosen);
            }
        }
        ui.unclip();
        dossier(ui, body.after(side + Look.GAP));
    }

    private void dossier(Ui ui, Rect area) {
        FactionCard card = state.card(chosen);
        ToClient.Dossier file = state.dossier(chosen);
        if (card == null || file == null) {
            Rect inner = ui.look.section(ui, area, ui.t("admin.dossier"), "");
            ui.paragraph(ui.t("admin.choose"), inner.x(), inner.y(), inner.w(), ui.look.muted);
            return;
        }
        if (file != loaded) {
            loaded = file;
            bonus.set(Integer.toString(file.bonusLand()));
            shield.set(Long.toString((file.shieldSeconds() + 59) / 60));
        }
        Rect inner = ui.look.section(ui, area, card.name() + " [" + card.tag() + "]", ui.t("fact.land") + " " + file.claims() + " / " + file.claimLimit());
        number(ui, inner.top(17), "admin.bonus", bonus, AdminAction.BONUS_LAND);
        number(ui, inner.below(20).top(17), "admin.shield", shield, AdminAction.SHIELD);
        Rect members = inner.inset(-6, 42, -6, 46);
        ui.look.columns(ui, members.top(13));
        ui.text(ui.t("tab.members"), members.x() + 6, members.y() + 3, ui.look.muted);
        ui.textEnd(Integer.toString(file.members().size()), members.right() - 6, members.y() + 3, ui.look.muted);
        Rect list = members.below(13);
        int offset = ui.scrollArea("admin:members", list, file.members().size() * 20);
        ui.clip(list);
        for (int i = 0; i < file.members().size(); i++) {
            ToClient.MemberView member = file.members().get(i);
            Rect row = new Rect(list.x(), list.y() + i * 20 - offset, Ui.across(list, file.members().size() * 20), 20);
            boolean founder = file.ranks().stream().anyMatch(rank -> rank.id().equals(member.rank()) && rank.kind() == me.danialisntcool.factionfriction.core.model.Rank.Kind.FOUNDER);
            ui.look.row(ui, row, ui.hover(row), false);
            ui.g.head(member.account(), row.x() + 6, row.y() + 4, 12);
            int right = row.right() - 4;
            if (founder) {
                right = ui.look.chip(ui, ui.t("fact.founder"), right, row.y() + 4, 0xFF8A6420);
            } else {
                right = ui.choice("kick:" + member.persona(), right, row.y() + 1, ui.t("members.kick"), Ui.Tone.QUIET, true, () -> person(AdminAction.KICK, member));
                right = ui.choice("crown:" + member.persona(), right, row.y() + 1, ui.t("admin.make_founder"), Ui.Tone.QUIET, true, () -> person(AdminAction.SET_FOUNDER, member));
            }
            ui.text(member.name(), row.x() + 23, row.y() + 6, right - row.x() - 27, member.online() ? ui.look.heading : ui.look.text);
        }
        ui.unclip();
        Rect actions = inner.base(40);
        if (ui.button("admin:rename", actions.top(19).column(0, 3, 3), ui.t("admin.rename"), Ui.Tone.PLAIN, true)) {
            rename(ui, card);
        }
        if (ui.button("admin:visit", actions.top(19).column(1, 3, 3), ui.t("admin.visit"), Ui.Tone.PLAIN, card.table() != null)) {
            send(AdminAction.VISIT, chosen);
            ui.port.close();
        }
        if (ui.button("admin:message", actions.top(19).column(2, 3, 3), ui.t("admin.refresh"), Ui.Tone.QUIET, true)) {
            send(AdminAction.INSPECT, chosen);
        }
        if (ui.button("admin:clear", actions.base(19).column(0, 2, 3), ui.t("admin.clear_land"), Ui.Tone.DANGER, file.claims() > 0)) {
            Dialogs.confirm(ui, ui.t("admin.clear_land"), ui.t("admin.clear_land_detail", card.name()), ui.t("admin.clear_land"), true, COLOR, () -> send(AdminAction.CLEAR_LAND, chosen));
        }
        if (ui.button("admin:disband", actions.base(19).column(1, 2, 3), ui.t("overview.disband"), Ui.Tone.DANGER, true)) {
            Dialogs.type(ui, ui.t("disband.title"), ui.t("disband.detail"), card.name(), ui.t("overview.disband"), COLOR, () -> send(AdminAction.DISBAND, chosen));
        }
    }

    private void person(AdminAction action, ToClient.MemberView member) {
        state.send(new ToServer.Admin(action, chosen, member.persona(), "", "", 0));
    }

    private void number(Ui ui, Rect area, String label, Field field, AdminAction action) {
        ui.text(ui.t(label), area.x(), area.y() + 5, area.w() - 112, ui.look.text);
        ui.tip(area.inset(0, 0, 112, 0), ui.t(label) + "\n" + String.join("\n", ui.wrap(ui.t(label + ".detail"), 200)));
        ui.field(label, new Rect(area.right() - 106, area.y(), 56, 16), field, "0", true);
        if (ui.button(label + ":set", new Rect(area.right() - 46, area.y(), 46, 16), ui.t("admin.set"), Ui.Tone.PRIMARY, field.get().matches("-?[0-9]+"))) {
            state.send(new ToServer.Admin(action, chosen, null, "", "", Integer.parseInt(field.get())));
        }
    }

    private void rename(Ui ui, FactionCard card) {
        var name = new Field(48, card.name());
        var tag = new Field(8, card.tag(), Character::isLetterOrDigit);
        ui.open(u -> {
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(240, 124), COLOR);
            u.text(u.t("admin.rename"), area.x(), area.y() + 1, area.w(), u.look.heading);
            u.text(u.t("settle.name"), area.x(), area.y() + 21, u.look.text);
            u.field("rename:name", new Rect(area.x(), area.y() + 32, area.w() - 66, 17), name, card.name(), true);
            u.text(u.t("settle.tag"), area.right() - 60, area.y() + 21, 60, u.look.text);
            u.field("rename:tag", new Rect(area.right() - 60, area.y() + 32, 60, 17), tag, card.tag(), true);
            Rect actions = area.base(19).end(180);
            if (u.button("rename:cancel", actions.column(0, 2, 4), u.t("action.cancel"), Ui.Tone.QUIET, true)) {
                u.dismiss();
            }
            if (u.button("rename:save", actions.column(1, 2, 4), u.t("action.save"), Ui.Tone.PRIMARY, !name.get().isBlank())) {
                if (!name.get().equals(card.name())) {
                    state.send(new ToServer.Admin(AdminAction.RENAME, card.id(), null, name.get(), "", 0));
                }
                if (!tag.get().equalsIgnoreCase(card.tag())) {
                    state.send(new ToServer.Admin(AdminAction.RETAG, card.id(), null, tag.get(), "", 0));
                }
                u.dismiss();
            }
        });
    }

    private void broadcast(Ui ui, Rect body) {
        Rect inner = ui.look.section(ui, body, ui.t("admin.broadcast"), text.get().length() + " / " + text.limit);
        ui.text(ui.t("inbox.subject"), inner.x(), inner.y(), ui.look.text);
        ui.field("admin:title", new Rect(inner.x(), inner.y() + 11, inner.w(), 17), title, ui.t("inbox.subject_hint"), true);
        ui.text(ui.t("inbox.text"), inner.x(), inner.y() + 35, ui.look.text);
        ui.area("admin:text", inner.inset(0, 46, 0, 26), text, ui.t("inbox.text_hint"));
        if (ui.button("admin:send", inner.base(19).end(Math.min(150, inner.w())), ui.t("admin.send_all"), Ui.Tone.PRIMARY,
            !title.get().isBlank() && !text.get().isBlank() && !state.cards().isEmpty())) {
            state.send(new ToServer.Admin(AdminAction.BROADCAST, null, null, title.get(), text.get(), 0));
            title.set("");
            text.set("");
        }
    }
}
