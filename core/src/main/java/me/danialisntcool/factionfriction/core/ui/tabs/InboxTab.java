package me.danialisntcool.factionfriction.core.ui.tabs;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.model.Permission;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;
import me.danialisntcool.factionfriction.core.ui.FactionSheet;
import me.danialisntcool.factionfriction.core.ui.Letters;
import me.danialisntcool.factionfriction.core.ui.Look;
import me.danialisntcool.factionfriction.core.ui.Pane;
import me.danialisntcool.factionfriction.core.ui.Rect;
import me.danialisntcool.factionfriction.core.ui.Ui;

import java.util.Locale;
import java.util.UUID;

public final class InboxTab implements Pane {
    private enum Filter {
        ALL, REQUESTS, MESSAGES, NEWS, SENT;

        boolean fits(ToClient.LetterView letter) {
            return switch (this) {
                case ALL -> letter.to() == null;
                case REQUESTS -> letter.kind().asks();
                case MESSAGES -> letter.kind().written() && letter.to() == null;
                case NEWS -> letter.kind() == Letter.Kind.NEWS || letter.kind() == Letter.Kind.WAR;
                case SENT -> letter.to() != null;
            };
        }
    }

    private static final int ROW = 27;

    private final ClientState state;
    private Filter filter = Filter.ALL;
    private UUID chosen;

    public InboxTab(ClientState state) {
        this.state = state;
    }

    @Override
    public void draw(Ui ui, Rect body) {
        toolbar(ui, body.top(18));
        Rect area = body.below(18 + Look.GAP);
        var letters = state.letters().stream().filter(filter::fits).toList();
        ToClient.LetterView open = state.letter(chosen);
        if (open == null || !filter.fits(open)) {
            open = null;
        }
        boolean wide = area.w() >= 260;
        int side = wide ? Math.min(168, area.w() * 9 / 20) : area.w();
        if (wide || open == null) {
            list(ui, area.left(side), letters, open);
        }
        if (wide) {
            reader(ui, area.after(side + Look.GAP), open);
        } else if (open != null) {
            reader(ui, area, open);
        }
    }

    private void toolbar(Ui ui, Rect area) {
        int x = area.x();
        for (Filter entry : Filter.values()) {
            String label = ui.t("inbox.filter." + entry.name().toLowerCase(Locale.ROOT));
            int width = ui.g.textWidth(label) + 12;
            if (x + width > area.right() - 70) {
                break;
            }
            if (ui.button("inbox:" + entry, new Rect(x, area.y(), width, 18), label, filter == entry ? Ui.Tone.PLAIN : Ui.Tone.QUIET, true)) {
                filter = entry;
                chosen = null;
            }
            x += width + 2;
        }
        if (ui.button("inbox:write", area.end(Math.min(area.right() - x - 4, ui.g.textWidth(ui.t("inbox.write")) + 18)), ui.t("inbox.write"),
            Ui.Tone.PRIMARY, state.can(Permission.MESSAGES))) {
            recipient(ui);
        }
    }

    private void recipient(Ui ui) {
        int color = state.own().color();
        ui.open(u -> {
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(236, 104), color);
            u.text(u.t("inbox.who"), area.x(), area.y() + 1, area.w(), u.look.heading);
            if (u.button("inbox:own", new Rect(area.x(), area.y() + 22, area.w(), 19), u.t("inbox.to_members"), Ui.Tone.PLAIN, true)) {
                Letters.compose(u, state, null, "");
            }
            if (u.button("inbox:other", new Rect(area.x(), area.y() + 44, area.w(), 19), u.t("inbox.to_faction"), Ui.Tone.PLAIN,
                state.rules.letters.get() && state.cards().size() > 1)) {
                FactionSheet.choose(u, state, u.t("inbox.choose"), card -> !card.id().equals(state.self().faction()), id -> Letters.compose(u, state, id, ""));
            }
            if (u.button("inbox:cancel", area.base(19), u.t("action.cancel"), Ui.Tone.QUIET, true)) {
                u.dismiss();
            }
        });
    }

    private void list(Ui ui, Rect area, java.util.List<ToClient.LetterView> letters, ToClient.LetterView open) {
        ui.look.section(ui, area, ui.t("inbox.filter." + filter.name().toLowerCase(Locale.ROOT)), Integer.toString(letters.size()));
        Rect list = area.inset(1, Look.HEADER + 1, 1, 21);
        Rect bar = ui.look.bar(ui, area, 21);
        if (ui.button("inbox:read", new Rect(bar.x(), bar.y() - 1, bar.w(), 15), ui.t("inbox.mark_read"), Ui.Tone.QUIET,
            letters.stream().anyMatch(letter -> !letter.read()))) {
            state.send(new ToServer.ReadLetter(null));
        }
        if (letters.isEmpty()) {
            ui.paragraph(ui.t("inbox.empty"), list.x() + 6, list.y() + 6, list.w() - 12, ui.look.muted);
            return;
        }
        int offset = ui.scrollArea("inbox", list, letters.size() * ROW);
        ui.clip(list);
        for (int i = 0; i < letters.size(); i++) {
            Rect row = new Rect(list.x(), list.y() + i * ROW - offset, Ui.across(list, letters.size() * ROW), ROW);
            if (row.bottom() < list.y() || row.y() > list.bottom()) {
                continue;
            }
            ToClient.LetterView letter = letters.get(i);
            boolean fresh = !letter.read() || letter.status() == Letter.Status.OPEN;
            ui.look.row(ui, row, ui.hover(row), letter == open);
            ui.look.seal(ui, row.x() + 5, row.y() + 7, Letters.color(state, letter));
            ui.text(Letters.title(ui, letter), row.x() + 23, row.y() + 5, row.w() - (fresh ? 34 : 27), fresh ? ui.look.heading : ui.look.text);
            String when = Letters.ago(ui, letter.sentAt());
            ui.textEnd(when, row.right() - 5, row.y() + 16, ui.look.muted);
            ui.text(Letters.sender(ui, letter), row.x() + 23, row.y() + 16, row.w() - 36 - ui.g.textWidth(when), ui.look.muted);
            if (fresh) {
                ui.g.fill(row.right() - 9, row.y() + 7, 4, 4, 0xFFA5371F);
            }
            if (ui.pressed(row, 0)) {
                ui.sound();
                chosen = letter.id();
                if (!letter.read()) {
                    state.send(new ToServer.ReadLetter(letter.id()));
                }
            }
        }
        ui.unclip();
    }

    private void reader(Ui ui, Rect area, ToClient.LetterView letter) {
        if (letter == null) {
            Rect inner = ui.look.section(ui, area, ui.t("inbox.reader"), "");
            ui.paragraph(ui.t("inbox.none_open"), inner.x(), inner.y(), inner.w(), ui.look.muted);
            return;
        }
        Rect inner = ui.look.section(ui, area, Letters.sender(ui, letter), Letters.ago(ui, letter.sentAt()));
        ui.look.seal(ui, inner.x(), inner.y() + 1, Letters.color(state, letter));
        int y = inner.y() + 1;
        for (String line : ui.wrap(Letters.title(ui, letter), inner.w() - 20)) {
            ui.text(line, inner.x() + 18, y, ui.look.heading);
            y += 10;
        }
        if (!letter.author().isEmpty()) {
            ui.text(ui.t("inbox.signed", letter.author()), inner.x() + 18, y, inner.w() - 18, ui.look.muted);
            y += 10;
        }
        y = Math.max(y, inner.y() + 14) + 4;
        ui.g.fill(inner.x(), y, inner.w(), 1, ui.look.line);
        Rect text = new Rect(inner.x(), y + 5, inner.w(), inner.bottom() - y - 28);
        if (letter.kind() != Letter.Kind.NEWS) {
            var lines = ui.wrap(Letters.body(ui, letter), text.w() - 6);
            int offset = ui.scrollArea("letter", text, lines.size() * 10);
            ui.clip(text);
            for (int i = 0; i < lines.size(); i++) {
                ui.text(lines.get(i), text.x(), text.y() + i * 10 - offset, ui.look.text);
            }
            ui.unclip();
        }
        actions(ui, ui.look.bar(ui, area, 25), letter);
    }

    private void actions(Ui ui, Rect bar, ToClient.LetterView letter) {
        int right = bar.right();
        if (letter.status() == Letter.Status.OPEN) {
            boolean may = state.can(letter.kind() == Letter.Kind.ALLIANCE ? Permission.DIPLOMACY : Permission.SIEGE);
            right = ui.choice("letter:no", right, bar.y(), ui.t("action.decline"), Ui.Tone.QUIET, may,
                () -> state.send(new ToServer.AnswerLetter(letter.id(), false)));
            ui.choice("letter:yes", right, bar.y(), ui.t("letter.accept." + letter.kind().name().toLowerCase(Locale.ROOT)), Ui.Tone.PRIMARY, may,
                () -> state.send(new ToServer.AnswerLetter(letter.id(), true)));
            return;
        }
        right = ui.choice("letter:delete", right, bar.y(), ui.t("action.delete"), Ui.Tone.QUIET, state.can(Permission.MESSAGES),
            () -> state.send(new ToServer.DeleteLetter(letter.id())));
        if (letter.from() != null && letter.to() == null && !letter.from().equals(state.self().faction()) && state.card(letter.from()) != null) {
            ui.choice("letter:reply", right, bar.y(), ui.t("inbox.reply"), Ui.Tone.PRIMARY, state.can(Permission.MESSAGES) && state.rules.letters.get(),
                () -> Letters.compose(ui, state, letter.from(), letter.kind().written() ? ui.fitted(ui.t("inbox.re", letter.title()), Letter.TITLE_LIMIT) : ""));
        }
        if (letter.status() != Letter.Status.NONE) {
            String status = ui.t("letter.status." + letter.status().name().toLowerCase(Locale.ROOT));
            ui.look.chip(ui, status, bar.x() + ui.g.textWidth(status) + 8, bar.y() + 3,
                letter.status() == Letter.Status.ACCEPTED ? ui.look.good : letter.status() == Letter.Status.DECLINED ? ui.look.bad : ui.look.muted);
        }
    }
}
