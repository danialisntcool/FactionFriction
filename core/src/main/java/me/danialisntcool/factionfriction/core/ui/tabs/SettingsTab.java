package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.config.Option;
import me.danialisntcool.factionfriction.core.config.Options;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.Field;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SettingsTab implements Pane {
    private static final int ROW = 20;
    private static final int LIST_TEXT = 4096;

    private final ClientState state;
    private final Map<String, Field> fields = new HashMap<>();
    private final Map<String, String> pending = new HashMap<>();
    private boolean server;

    public SettingsTab(ClientState state) {
        this.state = state;
    }

    static String words(String key) {
        String spaced = key.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT);
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    @Override
    public void draw(Ui ui, Rect body) {
        Rect top = body.top(18);
        Rect switcher = top.inset(0, 0, 40, 0).left(Math.min(220, top.w() - 40));
        if (ui.button("settings:mine", switcher.column(0, 2, 2), ui.t("settings.mine"), server ? Ui.Tone.QUIET : Ui.Tone.PRIMARY, true)) {
            server = false;
        }
        if (ui.button("settings:server", switcher.column(1, 2, 2), ui.t("settings.server"), server ? Ui.Tone.PRIMARY : Ui.Tone.QUIET, true)) {
            server = true;
        }
        Rect area = body.below(24);
        if (!server) {
            looks(ui, area.top(38));
            options(ui, area.below(44), state.prefs, true);
        } else {
            boolean operator = state.operator();
            if (!operator) {
                ui.text(ui.t("settings.read_only"), area.x(), area.y(), area.w(), ui.look.muted);
            }
            options(ui, operator ? area : area.below(14), state.rules, operator);
        }
    }

    private void looks(Ui ui, Rect area) {
        ui.text(ui.t("settings.style"), area.x(), area.y(), ui.look.text);
        Prefs.Look[] looks = Prefs.Look.values();
        for (int i = 0; i < looks.length; i++) {
            Rect button = area.below(12).top(22).column(i, looks.length, 4);
            if (ui.button("look:" + i, button, MainView.lookName(ui, looks[i]), state.prefs.look.get() == looks[i] ? Ui.Tone.PRIMARY : Ui.Tone.PLAIN, true)) {
                state.prefs.look.accept(looks[i].name());
                state.port.savePrefs();
            }
        }
    }

    private void options(Ui ui, Rect area, Options options, boolean editable) {
        List<Object> rows = new ArrayList<>();
        String section = null;
        for (Option<?> option : options.all()) {
            if (option == state.prefs.look || option == state.prefs.recentColors) {
                continue;
            }
            if (!option.section.equals(section)) {
                section = option.section;
                rows.add(section);
            }
            rows.add(option);
        }
        String id = options == state.prefs ? "prefs" : "rules";
        int offset = ui.scrollArea(id, area, rows.size() * ROW);
        ui.clip(area);
        for (int i = 0; i < rows.size(); i++) {
            Rect row = new Rect(area.x(), area.y() + i * ROW - offset, area.w() - 6, ROW);
            if (row.bottom() < area.y() || row.y() > area.bottom()) {
                continue;
            }
            if (rows.get(i) instanceof Option<?> option) {
                option(ui, row, option, editable, options == state.prefs);
            } else {
                ui.text(words((String) rows.get(i)), row.x(), row.y() + 9, ui.look.heading);
            }
        }
        ui.unclip();
    }

    private void option(Ui ui, Rect row, Option<?> option, boolean editable, boolean local) {
        ui.look.row(ui, row, ui.hover(row), false);
        int control = Math.min(option.type == Option.Type.TEXT || option.type == Option.Type.LIST ? row.w() / 2 : 96, row.w() / 2);
        Rect label = row.inset(4, 0, control + 8, 0);
        ui.text(words(option.key), label.x(), row.y() + 6, label.w(), ui.look.text);
        ui.tip(label, words(option.key) + "\n" + String.join("\n", ui.wrap(option.comment, 220)));
        Rect input = new Rect(row.right() - control - 3, row.y() + 2, control, 15);
        String path = (local ? "prefs." : "rules.") + option.path();
        switch (option.type) {
            case TOGGLE -> {
                boolean on = Boolean.TRUE.equals(option.get());
                if (ui.toggle(path, input.end(ui.g.textWidth(ui.t("settings.off")) + 20), ui.t(on ? "settings.on" : "settings.off"), on, editable)) {
                    commit(option, Boolean.toString(!on), local);
                }
            }
            case CHOICE -> {
                String shown = words(option.raw().toLowerCase(Locale.ROOT).replace('_', ' '));
                if (ui.button(path, input, shown, Ui.Tone.PLAIN, editable)) {
                    commit(option, option.choices.get((option.choices.indexOf(option.raw()) + 1) % option.choices.size()), local);
                }
            }
            case NUMBER -> {
                int step = Math.max(1, (Integer) option.get() >= 100 ? 10 : 1);
                if (ui.button(path + "-", input.left(15), "-", Ui.Tone.QUIET, editable)) {
                    commit(option, Long.toString((long) Math.max(option.min, (Integer) option.get() - step)), local);
                }
                if (ui.button(path + "+", input.end(15), "+", Ui.Tone.QUIET, editable)) {
                    commit(option, Long.toString((long) Math.min(option.max, (Integer) option.get() + step)), local);
                }
                entry(ui, path, input.inset(17, 0, 17, 0), option, editable, local);
            }
            default -> entry(ui, path, input, option, editable, local);
        }
    }

    private static String shown(Option<?> option) {
        return option.raw().replace("\n", ", ");
    }

    private void entry(Ui ui, String path, Rect area, Option<?> option, boolean editable, boolean local) {
        Field field = fields.computeIfAbsent(path, key -> new Field(LIST_TEXT, shown(option)));
        if (ui.field(path, area, field, "", editable)) {
            pending.put(path, field.get());
        }
        if (ui.focused("field:" + path) && !ui.take(me.danialisntcool.factionfriction.core.ui.Keys.ENTER)) {
            return;
        }
        String typed = pending.remove(path);
        if (typed != null && !typed.equals(shown(option))) {
            commit(option, option.type == Option.Type.LIST ? typed.replaceAll("\\s*,\\s*", "\n") : typed, local);
            ui.focus("");
        } else if (typed == null && !field.get().equals(shown(option))) {
            field.set(shown(option));
        }
    }

    private void commit(Option<?> option, String value, boolean local) {
        if (local) {
            option.accept(value);
            state.port.savePrefs();
        } else {
            state.send(new ToServer.SetRule(option.path(), value));
        }
    }
}
