package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Names;
import me.danialisntcool.factionfriction.core.net.ToServer;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

final class FoundPane {
    private static final String DRAFT = "draft";
    private static final int[] COLORS = {0xB5402F, 0xC9772B, 0xD3A634, 0x6E8F3A, 0x2F7A64, 0x2F6E9E, 0x4B4F9E, 0x84467F, 0xB9526B, 0x6B5140, 0x59626A, 0xD8D2C4};

    private final ClientState state;
    private final Field name = new Field(48, "");
    private final Field tag = new Field(8, "", Character::isLetterOrDigit);
    private int color = COLORS[(int) (System.nanoTime() >>> 8 & 7)];
    private int[] art;
    private boolean uploaded;
    private long sentAt;

    FoundPane(ClientState state) {
        this.state = state;
    }

    private int[] flag() {
        return art == null ? FlagArt.standard(color) : art;
    }

    private void refresh() {
        state.port.texture(DRAFT, FlagArt.SIZE, FlagArt.SIZE, flag());
        uploaded = true;
    }

    void dropped(List<Path> files, View parent) {
        FlagStudio studio = studio(parent);
        state.port.show(studio);
        studio.dropped(files);
    }

    private FlagStudio studio(View parent) {
        return new FlagStudio(state, flag(), color, name.get().isBlank() ? "" : name.get(), parent, painted -> {
            art = painted;
            uploaded = false;
        });
    }

    void draw(Ui ui) {
        if (!uploaded) {
            refresh();
        }
        Look.Frame frame = ui.look.frame(ui.width, ui.height, 7);
        ui.look.backdrop(ui, frame, color);
        MainView.corner(ui, frame, state);
        Rect head = frame.head();
        Rect body = frame.body();
        View current = ui.viewOwner();
        if (frame.tallHead()) {
            int size = Math.min(head.w(), head.h() > 150 ? head.w() : head.h());
            Rect flag = new Rect(head.x() + (head.w() - size) / 2, head.y(), size, size);
            ui.g.fill(flag.x() - 2, flag.y() - 3, 2, flag.h() + 6, 0xFF7A6040);
            ui.flag(DRAFT, flag, true);
            Rect under = head.h() > 150 ? new Rect(head.x(), flag.bottom() + 10, head.w(), 100) : frame.nav();
            flagButtons(ui, under, current);
            form(ui, body, true);
        } else {
            ui.g.scaledText(ui.t("found.title"), head.x(), head.y() + 5, 1.5f, ui.look.heading, ui.look.shadow);
            ui.paragraph(ui.t("found.detail"), head.x(), head.y() + 21, head.w(), ui.look.muted);
            int side = Math.min(112, body.w() / 3);
            int size = Math.min(side - 8, body.h() - 48);
            Rect flag = new Rect(body.x() + 4, body.y() + 4, size, size);
            ui.g.fill(flag.x() - 2, flag.y() - 3, 2, flag.h() + 6, 0xFF7A6040);
            ui.flag(DRAFT, flag, true);
            flagButtons(ui, new Rect(body.x(), flag.bottom() + 8, side - 4, 40), current);
            form(ui, body.after(side + 8), false);
        }
    }

    private void flagButtons(Ui ui, Rect area, View current) {
        if (ui.button("found:draw", area.row(0, 18, 2), ui.t("flag.draw"), Ui.Tone.PLAIN, true)) {
            state.port.show(studio(current));
        }
        if (ui.button("found:picture", area.row(1, 18, 2), ui.t("flag.upload"), Ui.Tone.PLAIN, true)) {
            FlagStudio studio = studio(current);
            state.port.show(studio);
            studio.pick();
        }
    }

    private void form(Ui ui, Rect area, boolean titled) {
        int y = area.y();
        if (titled) {
            ui.text(ui.t("found.title"), area.x(), y + 1, area.w() - 40, ui.look.heading);
            y = ui.paragraph(ui.t("found.detail"), area.x(), y + 14, area.w(), ui.look.muted) + 6;
        }
        int tagWidth = 62;
        ui.text(ui.t("found.name"), area.x(), y, ui.look.text);
        ui.text(ui.t("found.tag"), area.right() - tagWidth, y, ui.look.text);
        y += 11;
        ui.field("found:name", new Rect(area.x(), y, area.w() - tagWidth - 6, 18), name, ui.t("found.name_hint"), true);
        int tagMax = state.rules.tagMax.get();
        String automatic = name.get().isBlank() ? "" : Names.acronym(name.get(), tagMax);
        ui.field("found:tag", new Rect(area.right() - tagWidth, y, tagWidth, 18), tag, automatic.isEmpty() ? ui.t("found.auto") : automatic, true);
        y += 25;
        ui.text(ui.t("found.color"), area.x(), y, ui.look.text);
        y += 11;
        int size = Math.min(18, (area.w() - COLORS.length * 2) / (COLORS.length + 1));
        for (int i = 0; i < COLORS.length; i++) {
            Rect swatch = new Rect(area.x() + i * (size + 2), y, size, 16);
            ui.g.fill(swatch.x(), swatch.y(), swatch.w(), swatch.h(), 0xFF000000 | COLORS[i]);
            if (COLORS[i] == color) {
                ui.look.outline(ui, swatch, ui.look.heading);
                ui.look.outline(ui, swatch.inset(1), 0xFFF6F0E2);
            }
            if (ui.pressed(swatch, 0)) {
                choose(COLORS[i]);
                ui.sound();
            }
        }
        Rect custom = new Rect(area.x() + COLORS.length * (size + 2), y, size, 16);
        if (ui.iconButton("found:custom", custom, "picker", ui.t("found.custom_color"), false, true)) {
            ColorPicker.open(ui, ui.t("found.color"), color, color, this::choose);
        }
        y += 26;
        String problem = problem(ui);
        boolean waiting = System.currentTimeMillis() - sentAt < 2000;
        if (ui.button("found:create", new Rect(area.x(), y, Math.min(area.w(), 150), 20), ui.t(waiting ? "found.waiting" : "found.create"),
            Ui.Tone.PRIMARY, problem == null && !waiting)) {
            sentAt = System.currentTimeMillis();
            state.send(new ToServer.Create(name.get(), tag.get(), color, FlagArt.encode(flag())));
        }
        if (problem != null && !name.get().isEmpty()) {
            ui.text(problem, area.x() + 158, y + 6, area.w() - 158, ui.look.bad);
        }
        y += 28;
        invites(ui, new Rect(area.x(), y, area.w(), area.bottom() - y));
    }

    private void choose(int next) {
        color = next;
        uploaded = false;
    }

    private String problem(Ui ui) {
        String tidy = Names.tidy(name.get());
        if (!Names.validName(tidy, state.rules.nameMin.get(), state.rules.nameMax.get())) {
            return ui.t("found.name_length", state.rules.nameMin.get(), state.rules.nameMax.get());
        }
        return tag.get().length() > state.rules.tagMax.get() ? ui.t("found.tag_length", state.rules.tagMax.get()) : null;
    }

    private void invites(Ui ui, Rect area) {
        List<UUID> invites = state.self().invites();
        if (invites.isEmpty() || area.h() < 24) {
            return;
        }
        ui.text(ui.t("found.invites"), area.x(), area.y(), area.w(), ui.look.text);
        Rect list = area.below(12);
        int offset = ui.scrollArea("invites", list, invites.size() * 22);
        ui.clip(list);
        for (int i = 0; i < invites.size(); i++) {
            FactionCard card = state.card(invites.get(i));
            Rect row = new Rect(list.x(), list.y() + i * 22 - offset, list.w() - 6, 22);
            if (card == null || row.bottom() < list.y() || row.y() > list.bottom()) {
                continue;
            }
            ui.look.row(ui, row, ui.hover(row), false);
            ui.flag(card.texture(), new Rect(row.x() + 3, row.y() + 3, 15, 15), false);
            ui.text(card.name(), row.x() + 24, row.y() + 7, row.w() - 130, ui.look.heading);
            if (ui.button("join:" + card.id(), new Rect(row.right() - 100, row.y() + 3, 48, 15), ui.t("action.join"), Ui.Tone.PRIMARY, true)) {
                state.send(new ToServer.AnswerInvite(card.id(), true));
            }
            if (ui.button("skip:" + card.id(), new Rect(row.right() - 50, row.y() + 3, 48, 15), ui.t("action.decline"), Ui.Tone.QUIET, true)) {
                state.send(new ToServer.AnswerInvite(card.id(), false));
            }
        }
        ui.unclip();
    }
}
