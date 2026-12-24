package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.model.Tint;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.ui.tabs.WarTab;
import me.danialisntcool.factionfriction.core.war.Siege;

public final class Hud {
    private static final int WIDTH = 188;
    private static final int HEIGHT = 34;
    private static final long TITLE_MILLIS = 2600;
    private static final int SHOWN_TOASTS = 2;
    private static final int PANEL = 0xC8141210;
    private static final int LIGHT = 0xFFF3EBDA;
    private static final int SOFT = 0xFFBDB3A0;

    public static void draw(Canvas g, ClientState state, int width, int height, boolean playerList) {
        if (!state.connected()) {
            return;
        }
        ToClient.SiegeView siege = state.ownSiege();
        Prefs.Corner corner = state.prefs.siegeHud.get();
        if (siege != null && corner != Prefs.Corner.HIDDEN && !(playerList && corner == Prefs.Corner.TOP)) {
            score(g, state, siege, place(corner, width, height));
        }
        if (state.prefs.borderNotice.get()) {
            title(g, state, width, height);
        }
    }

    private static Rect place(Prefs.Corner corner, int width, int height) {
        int x = switch (corner) {
            case TOP_LEFT, BOTTOM_LEFT -> 6;
            case TOP_RIGHT, BOTTOM_RIGHT -> width - WIDTH - 6;
            default -> (width - WIDTH) / 2;
        };
        int y = corner == Prefs.Corner.BOTTOM_LEFT || corner == Prefs.Corner.BOTTOM_RIGHT ? height - HEIGHT - 26 : 6;
        return new Rect(x, y, WIDTH, HEIGHT);
    }

    private static void score(Canvas g, ClientState state, ToClient.SiegeView siege, Rect area) {
        FactionCard attacker = state.card(siege.attacker());
        FactionCard defender = state.card(siege.defender());
        if (attacker == null || defender == null) {
            return;
        }
        g.fill(area.x(), area.y(), area.w(), area.h(), PANEL);
        g.image(attacker.texture(), area.x() + 4, area.y() + 4, 16, 16, 0, 0, 1, 1, 0xFFFFFFFF);
        g.image(defender.texture(), area.right() - 20, area.y() + 4, 16, 16, 0, 0, 1, 1, 0xFFFFFFFF);
        String clock = WarTab.clock(state.secondsLeft(siege));
        int middle = area.x() + area.w() / 2;
        g.text(clock, middle - g.textWidth(clock) / 2, area.y() + 8, LIGHT, true);
        g.text(attacker.tag(), area.x() + 24, area.y() + 4, 0xFF000000 | Tint.legible(attacker.color()), true);
        g.text(Integer.toString(siege.attackScore()), area.x() + 24, area.y() + 13, LIGHT, true);
        g.text(defender.tag(), area.right() - 24 - g.textWidth(defender.tag()), area.y() + 4, 0xFF000000 | Tint.legible(defender.color()), true);
        String defense = Integer.toString(siege.defenseScore());
        g.text(defense, area.right() - 24 - g.textWidth(defense), area.y() + 13, LIGHT, true);
        bar(g, siege, attacker, defender, new Rect(area.x() + 4, area.y() + 24, area.w() - 8, 6));
        if (siege.preparing()) {
            String label = state.port.translate("hud.preparing");
            g.text(label, middle - g.textWidth(label) / 2, area.bottom() + 3, SOFT, true);
        } else if (siege.hold() != Siege.Hold.EMPTY) {
            String label = state.port.translate("hud.hold." + siege.hold().name().toLowerCase(java.util.Locale.ROOT));
            g.text(label, middle - g.textWidth(label) / 2, area.bottom() + 3, siege.hold() == Siege.Hold.ATTACKERS ? 0xFFF2A24C : SOFT, true);
        }
    }

    public static void bar(Canvas g, ToClient.SiegeView siege, FactionCard attacker, FactionCard defender, Rect area) {
        g.fill(area.x(), area.y(), area.w(), area.h(), 0xFF0C0B0A);
        int half = area.w() / 2 - 1;
        int left = Math.min(half, half * siege.attackScore() / Math.max(1, siege.goal()));
        int right = Math.min(half, half * siege.defenseScore() / Math.max(1, siege.goal()));
        g.fill(area.x() + half - left, area.y() + 1, left, area.h() - 2, 0xFF000000 | Tint.legible(attacker.color()));
        g.fill(area.x() + half + 2, area.y() + 1, right, area.h() - 2, 0xFF000000 | Tint.legible(defender.color()));
        g.fill(area.x() + half, area.y() - 1, 2, area.h() + 2, LIGHT);
    }

    private static void title(Canvas g, ClientState state, int width, int height) {
        long age = System.currentTimeMillis() - state.titleAt();
        if (age > TITLE_MILLIS || state.titleAt() == 0) {
            return;
        }
        int alpha = (int) (255 * Math.min(1, Math.min(age / 200.0, (TITLE_MILLIS - age) / 500.0)));
        if (alpha < 8) {
            return;
        }
        FactionCard card = state.card(state.standingIn());
        String name = card == null ? state.port.translate("map.wilderness") : card.name();
        int textWidth = g.textWidth(name);
        int total = textWidth + (card == null ? 0 : 20);
        int x = (width - total) / 2;
        int y = height / 5;
        g.fill(x - 8, y - 5, total + 16, 20, alpha * 170 / 255 << 24 | 0x141210);
        if (card != null) {
            g.fill(x - 8, y + 14, total + 16, 1, alpha << 24 | card.color());
            g.image(card.texture(), x, y - 3, 14, 14, 0, 0, 1, 1, alpha << 24 | 0xFFFFFF);
            x += 20;
        }
        g.text(name, x, y + 1, alpha << 24 | 0xF3EBDA, false);
    }

    public static void toasts(Canvas g, ClientState state, int width, int height) {
        if (!state.prefs.notices.get()) {
            return;
        }
        long now = System.currentTimeMillis();
        state.toasts.removeIf(toast -> now - toast.shownAt() > ClientState.TOAST_MILLIS);
        int y = height - 15;
        var newest = state.toasts.descendingIterator();
        for (int shown = 0; shown < SHOWN_TOASTS && newest.hasNext(); shown++) {
            ClientState.Toast toast = newest.next();
            long age = now - toast.shownAt();
            int alpha = (int) (255 * Math.min(1, Math.min(age / 120.0 + 0.2, (ClientState.TOAST_MILLIS - age) / 400.0)));
            if (alpha < 8) {
                continue;
            }
            String text = toast.text();
            int room = width - 40;
            while (g.textWidth(text) > room && text.length() > 4) {
                text = text.substring(0, text.length() - 4) + "...";
            }
            int w = g.textWidth(text) + 14;
            int x = (width - w) / 2;
            int mark = switch (toast.tone()) {
                case INFO -> 0xBDB3A0;
                case GOOD -> 0x8FCB7E;
                case BAD -> 0xE0705A;
                case WAR -> 0xF2A24C;
            };
            g.fill(x, y, w, 14, alpha * 210 / 255 << 24 | 0x141210);
            g.fill(x, y, 2, 14, alpha << 24 | mark);
            g.text(text, x + 8, y + 3, alpha << 24 | 0xF3EBDA, false);
            y -= 16;
        }
    }

    private Hud() {}
}
