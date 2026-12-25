package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.config.Option;
import me.danialisntcool.factionfriction.core.config.Options;
import me.danialisntcool.factionfriction.core.net.ToServer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class OptionsPane {
    private static final int ROW = 20;
    private static final int LIST_TEXT = 4096;

    private final ClientState state;
    private final Options options;
    private final boolean local;
    private final Map<String, Field> fields = new HashMap<>();
    private final Map<String, String> pending = new HashMap<>();
    private String section;

    public OptionsPane(ClientState state, boolean local) {
        this.state = state;
        this.local = local;
        this.options = local ? state.prefs : state.rules;
    }

    private String prefix() {
        return local ? "pref." : "rule.";
    }

    static String words(String key) {
        String spaced = key.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private String label(Ui ui, Option<?> option) {
        String key = prefix() + option.path();
        return ui.port.hasText(key) ? ui.t(key) : words(option.key);
    }

    private String detail(Ui ui, Option<?> option) {
        String key = prefix() + option.path() + ".detail";
        return ui.port.hasText(key) ? ui.t(key) : option.comment;
    }

    private String choice(Ui ui, Option<?> option) {
        String key = "choice." + option.raw().toLowerCase(Locale.ROOT);
        return ui.port.hasText(key) ? ui.t(key) : words(option.raw());
    }

    public void draw(Ui ui, Rect area, boolean editable) {
        List<String> sections = options.all().stream().map(option -> option.section).distinct().toList();
        if (section == null) {
            section = sections.get(0);
        }
        int side = Math.min(104, area.w() / 3);
        Rect index = area.left(side);
        ui.look.section(ui, index, ui.t("settings.sections"), "");
        Rect list = index.inset(1, Look.HEADER + 1, 1, 1);
        int from = ui.scrollArea(prefix() + "sections", list, sections.size() * 18);
        ui.clip(list);
        for (int i = 0; i < sections.size(); i++) {
            Rect row = new Rect(list.x(), list.y() + i * 18 - from, list.w(), 18);
            boolean active = sections.get(i).equals(section);
            ui.look.row(ui, row, ui.hover(row), active);
            ui.text(ui.t("section." + sections.get(i)), row.x() + 7, row.y() + 5, row.w() - 12, active ? ui.look.heading : ui.look.text);
            if (ui.pressed(row, 0) && !active) {
                section = sections.get(i);
                ui.sound();
            }
        }
        ui.unclip();
        List<Option<?>> rows = new ArrayList<>();
        for (Option<?> option : options.all()) {
            if (option.section.equals(section) && option != state.prefs.recentColors) {
                rows.add(option);
            }
        }
        Rect panel = area.after(side + Look.GAP);
        ui.look.section(ui, panel, ui.t("section." + section), editable ? "" : ui.t("settings.read_only"));
        Rect body = panel.inset(1, Look.HEADER + 1, 1, 1);
        int offset = ui.scrollArea(prefix() + section, body, rows.size() * ROW);
        ui.clip(body);
        for (int i = 0; i < rows.size(); i++) {
            Rect row = new Rect(body.x(), body.y() + i * ROW - offset, Ui.across(body, rows.size() * ROW), ROW);
            if (row.bottom() >= body.y() && row.y() <= body.bottom()) {
                option(ui, row, rows.get(i), editable);
            }
        }
        ui.unclip();
    }

    private void option(Ui ui, Rect row, Option<?> option, boolean editable) {
        ui.look.row(ui, row, ui.hover(row), false);
        int control = Math.min(option.type == Option.Type.TEXT || option.type == Option.Type.LIST ? row.w() / 2 : 92, row.w() / 2);
        Rect label = row.inset(7, 0, control + 10, 0);
        String name = label(ui, option);
        ui.text(name, label.x(), row.y() + 6, label.w(), ui.look.text);
        ui.tip(label, name + "\n" + String.join("\n", ui.wrap(detail(ui, option), 220)));
        Rect input = new Rect(row.right() - control - 5, row.y() + 2, control, 15);
        String path = prefix() + option.path();
        switch (option.type) {
            case TOGGLE -> {
                boolean on = Boolean.TRUE.equals(option.get());
                String shown = ui.t(on ? "settings.on" : "settings.off");
                if (ui.toggle(path, input.end(Math.max(ui.g.textWidth(ui.t("settings.off")), ui.g.textWidth(ui.t("settings.on"))) + 18), shown, on, editable)) {
                    commit(option, Boolean.toString(!on));
                }
            }
            case CHOICE -> {
                if (ui.button(path, input, choice(ui, option), Ui.Tone.QUIET, editable)) {
                    commit(option, option.choices.get((option.choices.indexOf(option.raw()) + 1) % option.choices.size()));
                }
            }
            case NUMBER -> {
                int step = (Integer) option.get() >= 100 ? 10 : 1;
                if (ui.button(path + "-", input.left(15), "-", Ui.Tone.QUIET, editable)) {
                    commit(option, Long.toString((long) Math.max(option.min, (Integer) option.get() - step)));
                }
                if (ui.button(path + "+", input.end(15), "+", Ui.Tone.QUIET, editable)) {
                    commit(option, Long.toString((long) Math.min(option.max, (Integer) option.get() + step)));
                }
                entry(ui, path, input.inset(17, 0, 17, 0), option, editable);
            }
            default -> entry(ui, path, input, option, editable);
        }
    }

    private static String shown(Option<?> option) {
        return option.raw().replace("\n", ", ");
    }

    private void entry(Ui ui, String path, Rect area, Option<?> option, boolean editable) {
        Field field = fields.computeIfAbsent(path, key -> new Field(LIST_TEXT, shown(option)));
        if (ui.field(path, area, field, "", editable)) {
            pending.put(path, field.get());
        }
        if (ui.focused("field:" + path) && !ui.take(Keys.ENTER)) {
            return;
        }
        String typed = pending.remove(path);
        if (typed != null && !typed.equals(shown(option))) {
            commit(option, option.type == Option.Type.LIST ? typed.replaceAll("\\s*,\\s*", "\n") : typed);
            ui.focus("");
        } else if (typed == null && !field.get().equals(shown(option))) {
            field.set(shown(option));
        }
    }

    private void commit(Option<?> option, String value) {
        if (local) {
            option.accept(value);
            state.port.savePrefs();
        } else {
            state.send(new ToServer.SetRule(option.path(), value));
        }
    }
}
