package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Names;
import me.danialisntcool.factionfriction.core.model.Site;
import me.danialisntcool.factionfriction.core.net.ToServer;

import java.nio.file.Path;
import java.util.List;

public final class SettleView extends View {
    private static final String DRAFT = "draft";
    private static final int[] COLORS = {0xB5402F, 0xC9772B, 0xD3A634, 0x6E8F3A, 0x2F7A64, 0x2F6E9E, 0x4B4F9E, 0x84467F, 0xB9526B, 0x6B5140, 0x59626A, 0xD8D2C4};

    private final ClientState state;
    private final Site table;
    private final Field name = new Field(48, "");
    private final Field tag = new Field(8, "", Character::isLetterOrDigit);
    private int color = COLORS[(int) (System.nanoTime() >>> 8 & 7)];
    private int[] art;
    private boolean uploaded;
    private long sentAt;

    public SettleView(ClientState state, Site table) {
        this.state = state;
        this.table = table;
    }

    private int[] flag() {
        return art == null ? FlagArt.standard(color) : art;
    }

    @Override
    public void dropped(List<Path> files) {
        FlagStudio studio = studio();
        state.port.show(studio);
        studio.dropped(files);
    }

    private FlagStudio studio() {
        return new FlagStudio(state, flag(), color, name.get().isBlank() ? "" : name.get(), this, painted -> {
            art = painted;
            uploaded = false;
        });
    }

    @Override
    public void draw(Ui ui) {
        if (state.own() != null) {
            state.port.show(new MainView(state, MainView.Tab.OVERVIEW));
            return;
        }
        if (!uploaded) {
            state.port.texture(DRAFT, FlagArt.SIZE, FlagArt.SIZE, flag());
            uploaded = true;
        }
        ui.look.dim(ui);
        boolean invited = !state.self().invites().isEmpty();
        int height = Math.min(ui.height - 8, invited ? 304 : 226);
        Rect area = ui.look.sheet(ui, new Rect(0, 0, ui.width, ui.height).center(Math.min(420, ui.width - 8), height), color);
        ui.text(ui.t("settle.title"), area.x(), area.y() + 1, area.w() - 20, ui.look.heading);
        if (ui.iconButton("settle:close", new Rect(area.right() - 11, area.y() - 3, 15, 15), "close", ui.t("action.close"), false, true)) {
            ui.port.close();
        }
        Rect body = area.inset(0, 20, 0, 0);
        Rect main = body.top(180);
        int side = Math.min(124, main.w() / 3);
        banner(ui, main.left(side));
        form(ui, main.after(side + Look.GAP));
        if (invited && body.h() > 180 + Look.GAP + 50) {
            InvitesView.list(ui, state, body.below(180 + Look.GAP));
        }
    }

    private void banner(Ui ui, Rect area) {
        Rect inner = ui.look.section(ui, area, ui.t("settle.flag"), "");
        int size = Math.min(inner.w() - 6, inner.h() - 46);
        Rect flag = new Rect(inner.x() + (inner.w() - size) / 2 + 1, inner.y() + 1, size, size);
        ui.g.fill(flag.x() - 3, flag.y() - 3, 2, flag.h() + 6, 0xFF7A5A34);
        ui.flag(DRAFT, flag, true);
        Rect buttons = inner.base(38);
        if (ui.button("settle:draw", buttons.row(0, 18, 2), ui.t("flag.draw"), Ui.Tone.PLAIN, true)) {
            state.port.show(studio());
        }
        if (ui.button("settle:picture", buttons.row(1, 18, 2), ui.t("flag.upload"), Ui.Tone.QUIET, true)) {
            FlagStudio studio = studio();
            state.port.show(studio);
            studio.pick();
        }
    }

    private void form(Ui ui, Rect area) {
        Rect inner = ui.look.section(ui, area, ui.t("settle.identity"), "X " + table.x() + "  Z " + table.z());
        int tagWidth = 64;
        ui.text(ui.t("settle.name"), inner.x(), inner.y(), ui.look.text);
        ui.text(ui.t("settle.tag"), inner.right() - tagWidth, inner.y(), tagWidth, ui.look.text);
        ui.field("settle:name", new Rect(inner.x(), inner.y() + 11, inner.w() - tagWidth - 6, 18), name, ui.t("settle.name_hint"), true);
        String automatic = name.get().isBlank() ? "" : Names.acronym(name.get(), state.rules.tagMax.get());
        ui.field("settle:tag", new Rect(inner.right() - tagWidth, inner.y() + 11, tagWidth, 18), tag,
            automatic.isEmpty() ? ui.t("settle.auto") : automatic, true);
        ui.text(ui.t("settle.color"), inner.x(), inner.y() + 38, ui.look.text);
        int columns = 7;
        int size = (inner.w() - (columns - 1) * 3) / columns;
        for (int i = 0; i <= COLORS.length; i++) {
            Rect swatch = new Rect(inner.x() + i % columns * (size + 3), inner.y() + 49 + i / columns * 19, size, 16);
            if (i == COLORS.length) {
                Rect custom = new Rect(swatch.x(), swatch.y(), inner.right() - swatch.x(), 16);
                if (ui.button("settle:custom", custom, ui.t("settle.custom_color"), Ui.Tone.QUIET, true)) {
                    ColorPicker.open(ui, ui.t("settle.color"), color, color, this::choose);
                }
                break;
            }
            ui.g.fill(swatch.x(), swatch.y(), swatch.w(), swatch.h(), 0xFF000000 | COLORS[i]);
            ui.look.outline(ui, swatch, COLORS[i] == color ? ui.look.heading : 0x40000000);
            if (COLORS[i] == color) {
                Icons.draw(ui.g, "check", swatch.x() + size / 2 - 4, swatch.y() + 4, Look.readable(color));
            }
            if (ui.pressed(swatch, 0)) {
                choose(COLORS[i]);
                ui.sound();
            }
        }
        String problem = problem(ui);
        int y = inner.y() + 92;
        ui.paragraph(problem != null && !name.get().isEmpty() ? problem : ui.t("settle.detail"), inner.x(), y, inner.w(),
            problem != null && !name.get().isEmpty() ? ui.look.bad : ui.look.muted);
        boolean waiting = System.currentTimeMillis() - sentAt < 2000;
        if (ui.button("settle:create", inner.base(20), ui.t(waiting ? "settle.waiting" : "settle.create"), Ui.Tone.PRIMARY, problem == null && !waiting)) {
            sentAt = System.currentTimeMillis();
            state.send(new ToServer.Create(table, name.get(), tag.get(), color, FlagArt.encode(flag())));
        }
    }

    private void choose(int next) {
        color = next;
        uploaded = false;
    }

    private String problem(Ui ui) {
        String tidy = Names.tidy(name.get());
        if (!Names.validName(tidy, state.rules.nameMin.get(), state.rules.nameMax.get())) {
            return ui.t("settle.name_length", state.rules.nameMin.get(), state.rules.nameMax.get());
        }
        return tag.get().length() > state.rules.tagMax.get() ? ui.t("settle.tag_length", state.rules.tagMax.get()) : null;
    }
}
