package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.tabs.LandTab;
import me.danialisntcool.factionfriction.core.ui.tabs.MembersTab;
import me.danialisntcool.factionfriction.core.ui.tabs.OverviewTab;
import me.danialisntcool.factionfriction.core.ui.tabs.PactsTab;
import me.danialisntcool.factionfriction.core.ui.tabs.RanksTab;
import me.danialisntcool.factionfriction.core.ui.tabs.SettingsTab;
import me.danialisntcool.factionfriction.core.ui.tabs.WarTab;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class MainView extends View {
    public enum Tab {
        OVERVIEW("hall"), MEMBERS("people"), RANKS("rank"), LAND("map"), PACTS("pact"), WAR("war"), SETTINGS("gear");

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
    private final FoundPane founding;
    private Tab tab;

    public MainView(ClientState state, Tab tab) {
        this.state = state;
        this.tab = tab;
        this.founding = new FoundPane(state);
        panes.put(Tab.OVERVIEW, new OverviewTab(state));
        panes.put(Tab.MEMBERS, new MembersTab(state));
        panes.put(Tab.RANKS, new RanksTab(state));
        panes.put(Tab.LAND, new LandTab(state));
        panes.put(Tab.PACTS, new PactsTab(state));
        panes.put(Tab.WAR, new WarTab(state));
        panes.put(Tab.SETTINGS, new SettingsTab(state));
    }

    public void show(Tab next) {
        tab = next;
    }

    @Override
    public void draw(Ui ui) {
        FactionCard own = state.own();
        if (own == null) {
            founding.draw(ui);
            return;
        }
        Tab[] tabs = Tab.values();
        Look.Frame frame = ui.look.frame(ui.width, ui.height, tabs.length);
        ui.look.backdrop(ui, frame, own.color());
        head(ui, frame, own);
        List<String> labels = java.util.Arrays.stream(tabs).map(entry -> ui.t(entry.key())).toList();
        for (int i = 0; i < tabs.length; i++) {
            Rect area = ui.look.tabArea(ui, frame, labels, i);
            boolean hot = ui.hover(area);
            ui.look.tab(ui, area, tabs[i].icon, labels.get(i), tabs[i] == tab, hot, own.color(), frame);
            if (!frame.labels()) {
                ui.tip(area, labels.get(i));
            }
            if (ui.pressed(area, 0) && tab != tabs[i]) {
                tab = tabs[i];
                ui.sound();
            }
        }
        corner(ui, frame, state);
        panes.get(tab).draw(ui, frame.body());
    }

    static void corner(Ui ui, Look.Frame frame, ClientState state) {
        Rect corner = frame.corner();
        Prefs.Look[] looks = Prefs.Look.values();
        Prefs.Look current = ui.prefs.look.get();
        if (ui.iconButton("corner:look", corner.left(15), "swap", ui.t("menu.switch_style") + "\n" + lookName(ui, current), false, true)) {
            ui.prefs.look.accept(looks[(current.ordinal() + 1) % looks.length].name());
            ui.port.savePrefs();
        }
        if (ui.iconButton("corner:close", corner.end(15), "close", ui.t("action.close"), false, true)) {
            ui.port.close();
        }
    }

    public static String lookName(Ui ui, Prefs.Look look) {
        return ui.t("style." + look.name().toLowerCase(Locale.ROOT));
    }

    private void head(Ui ui, Look.Frame frame, FactionCard own) {
        Rect head = frame.head();
        boolean mayEdit = state.can(Permission.EDIT_FACTION);
        if (!frame.tallHead()) {
            Rect flag = new Rect(head.x(), head.y(), head.h(), head.h());
            flagPlate(ui, flag, own, mayEdit);
            int x = flag.right() + 10;
            int room = frame.corner().x() - x - 8;
            float scale = ui.g.textWidth(own.name()) * 1.5f <= room ? 1.5f : 1;
            ui.g.scaledText(ui.fit(own.name(), (int) (room / scale)), x, head.y() + 5, scale, ui.look.heading, ui.look.shadow);
            ui.text("[" + own.tag() + "]  " + state.port.count("menu.members", own.members(), own.members()) + ", " + state.port.count("menu.chunks", own.land(), own.land()),
                x, head.y() + 20, head.right() - x, ui.look.text);
            if (!own.motto().isEmpty() && head.h() >= 40) {
                ui.text(own.motto(), x, head.y() + 32, head.right() - x, ui.look.muted);
            }
            return;
        }
        boolean roomy = head.h() > 150;
        int size = Math.min(head.w(), roomy ? head.w() : head.h() - 30);
        Rect flag = new Rect(head.x() + (head.w() - size) / 2, head.y(), size, size);
        flagPlate(ui, flag, own, mayEdit);
        int y = flag.bottom() + 8;
        ui.textCenter(own.name(), new Rect(head.x(), y, head.w(), 8), ui.look.heading);
        ui.textCenter("[" + own.tag() + "]", new Rect(head.x(), y + 11, head.w(), 8), ui.look.muted);
        if (!roomy) {
            return;
        }
        y += 28;
        if (!own.motto().isEmpty()) {
            y = ui.paragraph(own.motto(), head.x(), y, head.w(), ui.look.text) + 6;
        }
        String[][] facts = {
            {ui.t("fact.members"), Integer.toString(own.members())},
            {ui.t("fact.land"), state.self().claims() + "/" + state.self().claimLimit()},
            {ui.t("fact.loaded"), state.self().forced() + "/" + state.self().forceLimit()}
        };
        for (String[] fact : facts) {
            if (y + 12 > head.bottom()) {
                break;
            }
            ui.text(fact[0], head.x(), y, ui.look.muted);
            ui.textEnd(fact[1], head.right(), y, ui.look.text);
            y += 12;
        }
    }

    private void flagPlate(Ui ui, Rect area, FactionCard own, boolean mayEdit) {
        ui.g.fill(area.x() - 2, area.y() - 3, 2, area.h() + 6, 0xFF7A6040);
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
            new ToServer.Edit(own.name(), own.tag(), own.motto(), own.color(), me.danialisntcool.factionfriction.core.model.FlagArt.encode(art)))));
    }

    @Override
    public void dropped(List<Path> files) {
        if (state.own() == null) {
            founding.dropped(files, this);
        }
    }
}
