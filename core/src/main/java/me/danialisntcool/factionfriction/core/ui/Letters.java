package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.model.Letter;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.net.ToServer;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class Letters {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM);
    private static final long MINUTE = 60_000L;

    public static String day(Ui ui, long millis) {
        return DAY.withLocale(Locale.forLanguageTag(ui.port.language().replace('_', '-'))).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis));
    }

    public static String ago(Ui ui, long millis) {
        long minutes = Math.max(0, System.currentTimeMillis() - millis) / MINUTE;
        return minutes < 1 ? ui.t("time.now") : minutes < 60 ? ui.t("time.minutes", minutes)
            : minutes < 1440 ? ui.t("time.hours", minutes / 60) : day(ui, millis);
    }

    public static String title(Ui ui, ToClient.LetterView letter) {
        return letter.kind().written() ? letter.title()
            : letter.kind() == Letter.Kind.NEWS ? ui.port.translate("notice." + letter.title(), letter.args().toArray())
            : ui.port.translate("letter." + letter.title() + ".title", letter.args().toArray());
    }

    public static String body(Ui ui, ToClient.LetterView letter) {
        if (letter.kind().written()) {
            return letter.text();
        }
        if (letter.kind() == Letter.Kind.NEWS) {
            return title(ui, letter);
        }
        String body = ui.port.translate("letter." + letter.title(), letter.args().toArray());
        return letter.text().isEmpty() ? body : body + "\n\n" + ui.t("letter.reason", letter.text());
    }

    public static String sender(Ui ui, ToClient.LetterView letter) {
        return letter.to() != null ? ui.t("inbox.to", letter.toName())
            : letter.kind() == Letter.Kind.SERVER ? ui.t("inbox.server")
            : letter.kind() == Letter.Kind.NEWS ? ui.t("inbox.news")
            : letter.kind() == Letter.Kind.ANNOUNCEMENT ? ui.t("inbox.announcement", letter.author())
            : letter.fromName();
    }

    public static int color(ClientState state, ToClient.LetterView letter) {
        FactionCard card = state.card(letter.to() != null ? letter.to() : letter.from());
        return card != null ? card.color() : letter.kind() == Letter.Kind.SERVER ? 0xC79A48 : 0x7C6A4C;
    }

    public static void compose(Ui ui, ClientState state, UUID to, String subject) {
        FactionCard target = state.card(to);
        write(ui, target == null ? ui.t("inbox.announce") : ui.t("inbox.write_to", target.name()), subject, ui.t("action.send"),
            target == null ? state.own().color() : target.color(), (title, text) -> state.send(new ToServer.SendLetter(to, title, text)));
    }

    public static void write(Ui ui, String heading, String subject, String action, int color, BiConsumer<String, String> send) {
        var title = new Field(Letter.TITLE_LIMIT, subject);
        var text = new Field(Letter.TEXT_LIMIT, "").lines();
        ui.open(u -> {
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(Math.min(340, u.width - 12), Math.min(230, u.height - 8)), color);
            u.text(heading, area.x(), area.y() + 1, area.w(), u.look.heading);
            u.text(u.t("inbox.subject"), area.x(), area.y() + 21, u.look.text);
            u.field("letter:title", new Rect(area.x(), area.y() + 32, area.w(), 17), title, u.t("inbox.subject_hint"), true);
            u.text(u.t("inbox.text"), area.x(), area.y() + 56, u.look.text);
            u.textEnd(text.get().length() + "/" + text.limit, area.right(), area.y() + 56, u.look.muted);
            u.area("letter:text", area.inset(0, 67, 0, 26), text, u.t("inbox.text_hint"));
            Rect actions = area.base(19).end(Math.min(area.w(), 190));
            if (u.button("letter:cancel", actions.column(0, 2, 4), u.t("action.cancel"), Ui.Tone.QUIET, true)) {
                u.dismiss();
            }
            if (u.button("letter:send", actions.column(1, 2, 4), action, Ui.Tone.PRIMARY, !title.get().isBlank() && !text.get().isBlank())) {
                send.accept(title.get(), text.get());
                u.dismiss();
            }
        });
    }

    private Letters() {}
}
