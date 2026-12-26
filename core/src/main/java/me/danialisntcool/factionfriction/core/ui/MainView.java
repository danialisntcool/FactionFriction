package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.tabs.AlliancesTab;
import me.danialisntcool.factionfriction.core.ui.tabs.InboxTab;
import me.danialisntcool.factionfriction.core.ui.tabs.LandTab;
import me.danialisntcool.factionfriction.core.ui.tabs.MembersTab;
import me.danialisntcool.factionfriction.core.ui.tabs.OverviewTab;
import me.danialisntcool.factionfriction.core.ui.tabs.RanksTab;
import me.danialisntcool.factionfriction.core.ui.tabs.SettingsTab;
import me.danialisntcool.factionfriction.core.ui.tabs.WarTab;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

public final class MainView extends View {
    public enum Tab {
        OVERVIEW("hall", 0), INBOX("mail", 0), MEMBERS("people", 1), RANKS("rank", 1), LAND("map", 2), ALLIANCES("pact", 2), WAR("war", 2),
        SETTINGS("gear", 3);

        private static final int GROUPS = 4;

        final String icon;
        final int group;

        Tab(String icon, int group) {
            this.icon = icon;
            this.group = group;
        }

        String key() {
            return "tab." + name().toLowerCase(Locale.ROOT);
        }
    }

    private static final int CREST = 132;
    private static final int FLAG = 64;
    private static final int FRAME = 4;

    private final ClientState state;
    private final Map<Tab, Pane> panes = new EnumMap<>(Tab.class);
    private Tab tab;

    public MainView(ClientState state, Tab tab) {
        this.state = state;
        this.tab = tab;
        panes.put(Tab.OVERVIEW, new OverviewTab(state, this));
        panes.put(Tab.INBOX, new InboxTab(state));
        panes.put(Tab.MEMBERS, new MembersTab(state));
        panes.put(Tab.RANKS, new RanksTab(state));
        panes.put(Tab.LAND, new LandTab(state));
        panes.put(Tab.ALLIANCES, new AlliancesTab(state));
        panes.put(Tab.WAR, new WarTab(state));
        panes.put(Tab.SETTINGS, new SettingsTab(state));
    }

    public void show(Tab next) {
        tab = next;
    }

    private int badge(Tab entry) {
        return entry == Tab.INBOX ? state.unread() : entry == Tab.WAR ? state.ownWars().size() : 0;
    }

    @Override
    public void draw(Ui ui) {
        FactionCard own = state.own();
        if (own == null) {
            new InvitesView(state).draw(ui);
            return;
        }
        Tab[] tabs = Tab.values();
        Look.Frame frame = ui.look.frame(ui.width, ui.height, tabs.length, Tab.GROUPS, CREST);
        ui.look.backdrop(ui, frame, own.color());
        crest(ui, frame, own);
        foot(ui, frame);
        for (int i = 0; i < tabs.length; i++) {
            Rect area = frame.entry(i, tabs[i].group);
            String label = ui.t(tabs[i].key());
            ui.look.tab(ui, area, tabs[i].icon, label, tabs[i] == tab, ui.hover(area), badge(tabs[i]), own.color(), frame.labels());
            if (i + 1 < tabs.length && tabs[i + 1].group != tabs[i].group) {
                ui.look.groove(ui, area);
            }
            if (!frame.labels()) {
                ui.tip(area, label);
            }
            if (ui.pressed(area, 0) && tab != tabs[i]) {
                tab = tabs[i];
                ui.sound();
            }
        }
        title(ui, frame, ui.t(tab.key()), ui.t(tab.key() + ".detail"));
        panes.get(tab).draw(ui, frame.body());
    }

    static void title(Ui ui, Look.Frame frame, String title, String detail) {
        Rect area = frame.title();
        ui.g.scaledText(title, area.x(), area.y() + 8, 1.25f, ui.look.heading, false);
        int from = area.x() + (int) (ui.g.textWidth(title) * 1.25f) + 10;
        ui.text(detail, from, area.y() + 10, frame.close().x() - from - 8, ui.look.muted);
        if (ui.iconButton("frame:close", frame.close(), "close", ui.t("action.close"), false, true)) {
            ui.port.close();
        }
    }

    private void crest(Ui ui, Look.Frame frame, FactionCard own) {
        Rect area = frame.crest();
        boolean mayEdit = state.can(Permission.EDIT_FACTION);
        int cloth = area.h() - Look.SEAM;
        if (!frame.labels()) {
            int size = Math.min(area.w() - 6, cloth - 5);
            flag(ui, new Rect(area.x() + (area.w() - size) / 2, area.y() + 3, size, size), own, mayEdit);
            return;
        }
        int size = Math.max(20, Math.min(FLAG, cloth - 6 - 2 * FRAME - 27)) + 2 * FRAME;
        Rect plate = new Rect(area.x() + (area.w() - size) / 2, area.y() + 6, size, size);
        flag(ui, plate, own, mayEdit);
        Rect name = new Rect(area.x() + 5, plate.bottom() + 5, area.w() - 10, 9);
        ui.textCenter(ui.fit(own.name(), name.w()), name, ui.look.cream);
        ui.textCenter("[" + own.tag() + "]", name.move(0, 11), ui.look.gold);
        int room = area.y() + cloth - name.y() - 21;
        if (room < 10 || own.motto().isEmpty()) {
            return;
        }
        ui.textCenter(ui.fit(own.motto(), name.w()), name.move(0, 22), ui.look.creamMuted);
        ui.tip(name.move(0, 22), own.motto());
    }

    private void foot(Ui ui, Look.Frame frame) {
        Rect area = frame.foot();
        var self = state.self();
        var member = self.members().stream().filter(entry -> entry.persona().equals(self.persona())).findFirst().orElse(null);
        if (area.h() == 0 || member == null) {
            return;
        }
        Rect face = new Rect(area.x() + 8, area.y() + 6, 16, 16);
        ui.g.fill(face.x() - 1, face.y() - 1, face.w() + 2, face.h() + 2, 0xFF150D08);
        ui.g.head(member.account(), face.x(), face.y(), face.w());
        int x = face.right() + 6;
        int room = area.right() - 6 - x;
        ui.text(member.name(), x, area.y() + 5, room, ui.look.cream);
        var rank = state.rank();
        if (rank != null) {
            ui.g.fill(x, area.y() + 17, 4, 4, Look.opaque(rank.color));
            ui.text(state.rankName(rank.name), x + 8, area.y() + 15, room - 8, ui.look.creamMuted);
        }
    }

    private void flag(Ui ui, Rect plate, FactionCard own, boolean mayEdit) {
        Rect area = ui.look.plate(ui, plate);
        ui.flag(own.texture(), area, false);
        if (!mayEdit) {
            return;
        }
        if (ui.hover(plate)) {
            ui.g.fill(area.x(), area.y(), area.w(), area.h(), 0x70000000);
            Icons.draw(ui.g, "pencil", area.x() + area.w() / 2 - 4, area.y() + area.h() / 2 - 4, 0xFFFFFFFF);
        }
        ui.tip(plate, ui.t("flag.edit"));
        if (ui.pressed(plate, 0)) {
            ui.sound();
            editFlag(state, own, this);
        }
    }
    public static void editFlag(ClientState state, FactionCard own, View parent) {
        state.port.show(new FlagStudio(state, own.flag(), own.color(), own.name(), parent, art -> state.send(
            new ToServer.Edit(own.name(), own.tag(), own.motto(), own.color(), FlagArt.encode(art)))));
    }
}
