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
        OVERVIEW("hall"), INBOX("mail"), MEMBERS("people"), RANKS("rank"), LAND("map"), ALLIANCES("pact"), WAR("war"), SETTINGS("gear");

        final String icon;

        Tab(String icon) {
            this.icon = icon;
        }

        String key() {
            return "tab." + name().toLowerCase(Locale.ROOT);
        }
    }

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
        Look.Frame frame = ui.look.frame(ui.width, ui.height, tabs.length);
        ui.look.backdrop(ui, frame, own.color());
        crest(ui, frame, own);
        for (int i = 0; i < tabs.length; i++) {
            Rect area = navigation(frame, i, tabs.length);
            String label = ui.t(tabs[i].key());
            ui.look.tab(ui, area, tabs[i].icon, label, tabs[i] == tab, ui.hover(area), badge(tabs[i]), own.color(), frame.labels());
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

    static Rect navigation(Look.Frame frame, int index, int count) {
        return frame.nav().row(index, frame.nav().h() / count, 0);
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
        if (!frame.labels()) {
            flag(ui, area.center(20, 20), own, mayEdit);
            return;
        }
        int size = Math.max(24, Math.min(64, area.h() - 40));
        Rect plate = new Rect(area.x() + (area.w() - size) / 2, area.y() + 8, size, size);
        flag(ui, plate, own, mayEdit);
        Rect name = new Rect(area.x() + 6, plate.bottom() + 7, area.w() - 12, 9);
        ui.textCenter(own.name(), name, ui.look.cream);
        ui.textCenter("[" + own.tag() + "]", name.move(0, 11), ui.look.creamMuted);
        int room = area.bottom() - name.y() - 34;
        if (room < 10 || own.motto().isEmpty()) {
            return;
        }
        var lines = ui.wrap(own.motto(), name.w());
        for (int i = 0; i < Math.min(lines.size(), room / 10); i++) {
            ui.textCenter(lines.get(i), name.move(0, 27 + i * 10), ui.look.creamMuted);
        }
    }

    private void flag(Ui ui, Rect area, FactionCard own, boolean mayEdit) {
        ui.g.fill(area.x() - 3, area.y() - 3, 2, area.h() + 6, 0xFFC79A48);
        ui.flag(own.texture(), area, true);
        if (!mayEdit) {
            return;
        }
        if (ui.hover(area)) {
            ui.g.fill(area.x(), area.y(), area.w(), area.h(), 0x70000000);
            Icons.draw(ui.g, "pencil", area.x() + area.w() / 2 - 4, area.y() + area.h() / 2 - 4, 0xFFFFFFFF);
        }
        ui.tip(area, ui.t("flag.edit"));
        if (ui.pressed(area, 0)) {
            ui.sound();
            editFlag(state, own, this);
        }
    }

    public static void editFlag(ClientState state, FactionCard own, View parent) {
        state.port.show(new FlagStudio(state, own.flag(), own.color(), own.name(), parent, art -> state.send(
            new ToServer.Edit(own.name(), own.tag(), own.motto(), own.color(), FlagArt.encode(art)))));
    }
}
