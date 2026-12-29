package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.client.Eye;
import me.danialisntcool.factionfriction.core.client.FactionCard;
import me.danialisntcool.factionfriction.core.config.Prefs;
import me.danialisntcool.factionfriction.core.model.Clock;
import me.danialisntcool.factionfriction.core.model.Tint;
import me.danialisntcool.factionfriction.core.net.ToClient;
import me.danialisntcool.factionfriction.core.ui.tabs.WarTab;
import me.danialisntcool.factionfriction.core.war.Siege;

import java.util.List;

public final class Hud {
    private static final int WIDTH = 188;
    private static final int HEIGHT = 34;
    private static final long TITLE_MILLIS = 2600;
    private static final long MENU_MILLIS = 3000;
    private static final int MENU_NOTICES = 2;
    private static final int HUD_NOTICES = 4;
    private static final int NOTICE = 210;
    private static final int PANEL = 0xC8141210;
    private static final int ARRIVED = 5;
    private static final int LIGHT = 0xFFF3EBDA;
    private static final int SOFT = 0xFFBDB3A0;

    public static void draw(Canvas g, ClientState state, int width, int height, boolean playerList, int inset) {
        if (!state.connected()) {
            return;
        }
        rallies(g, state, width, height);
        notices(g, state, width, height, inset, 0);
        ToClient.SiegeView siege = state.ownSiege();
        Prefs.Corner corner = state.prefs.siegeHud.get();
        if (siege != null && corner != Prefs.Corner.HIDDEN && !(playerList && corner == Prefs.Corner.TOP)) {
            score(g, state, siege, place(corner, width, height));
        }
        if (state.prefs.borderNotice.get()) {
            title(g, state, width, height);
        }
    }

    private static void rallies(Canvas g, ClientState state, int width, int height) {
        var rallies = state.rallies();
        if (rallies.isEmpty()) {
            return;
        }
        Eye eye = state.port.eye();
        int color = 0xFF000000 | Tint.legible(state.own().color());
        for (ToClient.Rally rally : rallies) {
            double x = rally.place().x() + 0.5;
            double y = rally.place().y() + 2.4;
            double z = rally.place().z() + 0.5;
            long distance = Math.round(eye.distance(x, y, z));
            if (distance < ARRIVED) {
                continue;
            }
            Eye.Spot spot = eye.project(x, y, z, width, height, 34, 58, 64);
            int left = spot.x() - 7;
            int top = spot.y() - 7;
            g.fill(left - 1, top - 1, 16, 16, 0xFF141210);
            g.fill(left, top, 14, 14, color);
            g.head(rally.account(), left + 1, top + 1, 12);
            g.fill(spot.x() - 1, top + 15, 2, 3, color);
            label(g, rally.name(), spot.x(), top + 20, LIGHT);
            label(g, state.port.translate("rally.distance", distance), spot.x(), top + 30, color);
        }
    }

    private static void label(Canvas g, String text, int middle, int y, int color) {
        int width = g.textWidth(text);
        g.fill(middle - width / 2 - 2, y - 1, width + 4, 10, 0x90141210);
        g.text(text, middle - width / 2, y, color, false);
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
        String clock = Clock.text(state.secondsLeft(siege));
        int middle = area.x() + area.w() / 2;
        g.text(clock, middle - g.textWidth(clock) / 2, area.y() + 8, LIGHT, true);
        g.text(attacker.tag(), area.x() + 24, area.y() + 4, 0xFF000000 | Tint.legible(attacker.color()), true);
        g.text(Integer.toString(siege.attackScore()), area.x() + 24, area.y() + 13, LIGHT, true);
        g.text(defender.tag(), area.right() - 24 - g.textWidth(defender.tag()), area.y() + 4, 0xFF000000 | Tint.legible(defender.color()), true);
        String defense = Integer.toString(siege.defenseScore());
        g.text(defense, area.right() - 24 - g.textWidth(defense), area.y() + 13, LIGHT, true);
        bar(g, siege, attacker, defender, new Rect(area.x() + 4, area.y() + 24, area.w() - 8, 6));
        boolean resting = siege.preparing() || siege.awaited() != null;
        String label = resting || siege.tableInReach() || siege.hold() == Siege.Hold.EMPTY ? WarTab.objective(state, siege)
            : state.port.translate("hud.hold." + siege.hold().name().toLowerCase(java.util.Locale.ROOT));
        List<String> lines = lines(g, label, area.w() - 8);
        g.fill(area.x(), area.bottom(), area.w(), lines.size() * 10 + 3, 0x90141210);
        for (int i = 0; i < lines.size(); i++) {
            g.text(lines.get(i), middle - g.textWidth(lines.get(i)) / 2, area.bottom() + 2 + i * 10, resting ? SOFT : 0xFFF2C27C, false);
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
        int y = Math.max(height / 5, state.ownSiege() != null && state.prefs.siegeHud.get() == Prefs.Corner.TOP ? HEIGHT + 42 : 0);
        g.fill(x - 8, y - 5, total + 16, 20, alpha * 170 / 255 << 24 | 0x141210);
        if (card != null) {
            g.fill(x - 8, y + 14, total + 16, 1, alpha << 24 | card.color());
            g.image(card.texture(), x, y - 3, 14, 14, 0, 0, 1, 1, alpha << 24 | 0xFFFFFF);
            x += 20;
        }
        g.text(name, x, y + 1, alpha << 24 | 0xF3EBDA, false);
    }

    static void notices(Canvas g, ClientState state, int width, int height, int inset, long openedAt) {
        Prefs.Corner corner = state.prefs.noticeCorner.get();
        if (!state.prefs.notices.get() || corner == Prefs.Corner.HIDDEN) {
            return;
        }
        long now = System.currentTimeMillis();
        long lasting = state.prefs.noticeSeconds.get() * 1000L;
        state.toasts.removeIf(toast -> now - toast.shownAt() > lasting);
        boolean bottom = corner == Prefs.Corner.BOTTOM_LEFT || corner == Prefs.Corner.BOTTOM_RIGHT;
        boolean shared = !bottom && state.ownSiege() != null && state.prefs.siegeHud.get() == Prefs.Corner.TOP;
        int room = Math.max(110, Math.min(NOTICE, shared ? (width - WIDTH) / 2 - 14 : width - 24));
        if (shared && corner == Prefs.Corner.TOP || corner == state.prefs.siegeHud.get() && state.ownSiege() != null) {
            inset += bottom ? 0 : HEIGHT + 32;
        }
        int y = bottom ? height - 30 - inset : 6 + inset;
        long life = openedAt == 0 ? lasting : Math.min(lasting, MENU_MILLIS);
        int left = openedAt == 0 ? HUD_NOTICES : MENU_NOTICES;
        var newest = state.toasts.descendingIterator();
        while (newest.hasNext() && left > 0) {
            ClientState.Toast toast = newest.next();
            if (toast.shownAt() < openedAt) {
                break;
            }
            double show = Math.min(1, (now - toast.since()) / 160.0);
            double leave = Math.min(1, (life - (now - toast.shownAt())) / 300.0);
            int alpha = (int) (255 * Math.max(0, Math.min(show, leave)));
            if (alpha < 8) {
                continue;
            }
            left--;
            String text = toast.times() > 1 ? toast.text() + " (" + toast.times() + ")" : toast.text();
            List<String> lines = lines(g, text, room - 28);
            int w = 0;
            for (String line : lines) {
                w = Math.max(w, g.textWidth(line));
            }
            w += 28;
            int h = lines.size() * 10 + 9;
            y -= bottom ? h : 0;
            int slide = (int) Math.round((1 - show) * 14);
            int x = switch (corner) {
                case TOP_LEFT, BOTTOM_LEFT -> 6 - slide;
                case TOP -> (width - w) / 2;
                default -> width - w - 6 + slide;
            };
            int mark = switch (toast.tone()) {
                case INFO -> 0xC79A48;
                case GOOD -> 0x7DB56B;
                case BAD -> 0xD9634B;
                case WAR -> 0xF2A24C;
            };
            String icon = switch (toast.tone()) {
                case INFO -> "mail";
                case GOOD -> "check";
                case BAD -> "close";
                case WAR -> "war";
            };
            g.fill(x, y, w, h, alpha * 225 / 255 << 24 | 0x1C1411);
            g.fill(x, y, w, 1, alpha * 120 / 255 << 24 | mark);
            g.fill(x, y + h - 1, w, 1, alpha * 120 / 255 << 24);
            g.fill(x, y, 3, h, alpha << 24 | mark);
            Icons.draw(g, icon, x + 8, y + 5, alpha << 24 | mark);
            for (int i = 0; i < lines.size(); i++) {
                g.text(lines.get(i), x + 22, y + 5 + i * 10, alpha << 24 | 0xF3EBDA, false);
            }
            y += bottom ? -4 : h + 4;
        }
    }

    private static List<String> lines(Canvas g, String text, int room) {
        var lines = new java.util.ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && g.textWidth(line + " " + word) > room) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.length() == 0 ? "" : " ").append(word);
        }
        lines.add(line.toString());
        return lines.size() > 4 ? lines.subList(0, 4) : lines;
    }

    private Hud() {}
}
