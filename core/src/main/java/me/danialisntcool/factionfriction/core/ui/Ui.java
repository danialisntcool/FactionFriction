package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientPort;
import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.config.Prefs;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Ui {
    public enum Tone { PLAIN, PRIMARY, DANGER, QUIET }

    public interface Overlay {
        void draw(Ui ui);
    }

    public record KeyPress(int code, int modifiers) {}

    private record Event(int kind, int code, int modifiers, double amount) {}

    private static final int PRESS = 0;
    private static final int RELEASE = 1;
    private static final int KEY = 2;
    private static final int TYPE = 3;
    private static final int WHEEL = 4;
    private static final int SCROLL_STEP = 18;

    public final ClientState state;
    public final ClientPort port;
    public final Prefs prefs;
    public Canvas g;
    public final Look look = Look.STANDARD;
    public int width;
    public int height;
    public int mouseX;
    public int mouseY;
    public int modifiers;

    private final Deque<Event> events = new ArrayDeque<>();
    private final boolean[] held = new boolean[8];
    private final List<KeyPress> keys = new ArrayList<>();
    private final StringBuilder typed = new StringBuilder();
    private final Map<String, Double> scrolls = new HashMap<>();
    private final Deque<Rect> clips = new ArrayDeque<>();
    private List<String> focusOrder = new ArrayList<>();
    private List<String> nextOrder = new ArrayList<>();
    private int pressed = -1;
    private boolean releasedNow;
    private double wheel;
    private String focus = "";
    private boolean keyboardFocus;
    private String capture = "";
    private int captureX;
    private int captureY;
    private double captureScroll;
    private boolean live = true;
    private static final int MENU_INSET = 26;
    private static final int CHOICE_PADDING = 14;

    private final long openedAt = System.currentTimeMillis();
    private Overlay overlay;
    private View owner;
    private String tip;

    public Ui(ClientState state) {
        this.state = state;
        this.port = state.port;
        this.prefs = state.prefs;
        Icons.upload(port);
    }

    public View viewOwner() {
        return owner;
    }

    public void press(int button) {
        events.add(new Event(PRESS, button, 0, 0));
    }

    public void release(int button) {
        events.add(new Event(RELEASE, button, 0, 0));
    }

    public void key(int code, int mods) {
        events.add(new Event(KEY, code, mods, 0));
    }

    public void type(int codepoint) {
        events.add(new Event(TYPE, codepoint, 0, 0));
    }

    public void scroll(double amount) {
        events.add(new Event(WHEEL, 0, 0, amount));
    }

    public void frame(Canvas canvas, View view, int screenWidth, int screenHeight, int x, int y) {
        g = canvas;
        width = screenWidth;
        height = screenHeight;
        mouseX = x;
        mouseY = y;
        owner = view;
        pump();
        tip = null;
        nextOrder = new ArrayList<>();
        Overlay shown = overlay;
        live = shown == null;
        view.draw(this);
        g.raise();
        Hud.notices(g, state, width, height, MENU_INSET, openedAt);
        if (shown != null) {
            g.raise();
            g.fill(0, 0, width, height, 0x90000000);
            live = true;
            nextOrder.clear();
            shown.draw(this);
        }
        if (tip != null) {
            g.raise();
            drawTip();
        }
        focusOrder = nextOrder;
        navigate();
        keys.clear();
        typed.setLength(0);
        pressed = -1;
        wheel = 0;
        if (releasedNow) {
            capture = "";
            releasedNow = false;
        }
    }

    private void pump() {
        boolean button = false;
        while (!events.isEmpty()) {
            Event next = events.peek();
            if (next.kind <= RELEASE) {
                if (button) {
                    return;
                }
                button = true;
            }
            events.poll();
            switch (next.kind) {
                case PRESS -> {
                    pressed = next.code;
                    held[next.code & 7] = true;
                    keyboardFocus = false;
                    focus = "";
                }
                case RELEASE -> {
                    held[next.code & 7] = false;
                    releasedNow = true;
                }
                case KEY -> {
                    keys.add(new KeyPress(next.code, next.modifiers));
                    modifiers = next.modifiers;
                }
                case TYPE -> typed.appendCodePoint(next.code);
                default -> wheel += next.amount;
            }
        }
    }

    private void navigate() {
        for (KeyPress key : keys) {
            if (key.code == Keys.TAB && !focusOrder.isEmpty()) {
                int step = (key.modifiers & Keys.SHIFT) != 0 ? -1 : 1;
                int index = focusOrder.indexOf(focus);
                focus = focusOrder.get(index < 0 ? step > 0 ? 0 : focusOrder.size() - 1 : Math.floorMod(index + step, focusOrder.size()));
                keyboardFocus = true;
            }
        }
    }

    public boolean escape() {
        if (overlay != null) {
            overlay = null;
            return true;
        }
        return false;
    }

    public void open(Overlay next) {
        overlay = next;
        focus = "";
    }

    public void dismiss() {
        overlay = null;
        focus = "";
    }

    public boolean hasOverlay() {
        return overlay != null;
    }

    public String t(String key, Object... args) {
        return port.translate(key, args);
    }

    public boolean hover(Rect area) {
        return live && area.contains(mouseX, mouseY) && (clips.isEmpty() || clips.peek().contains(mouseX, mouseY))
            && (capture.isEmpty() || held[0] && area.contains(captureX, captureY));
    }

    public boolean pressed(Rect area, int button) {
        return pressed == button && capture.isEmpty() && hover(area);
    }

    public boolean take(int code) {
        return live && keys.removeIf(key -> key.code == code);
    }

    public boolean takeCommand(int code) {
        return live && keys.removeIf(key -> key.code == code && Keys.command(key.modifiers));
    }

    public double wheel(Rect area) {
        if (wheel != 0 && live && area.contains(mouseX, mouseY)) {
            double amount = wheel;
            wheel = 0;
            return amount;
        }
        return 0;
    }

    public boolean grab(String id, Rect area, int button) {
        if (pressed(area, button)) {
            capture = id;
            captureX = mouseX;
            captureY = mouseY;
        }
        return capture.equals(id);
    }

    public boolean pressed1() {
        return pressed == 1;
    }

    public boolean dropped(String id) {
        return capture.equals(id) && releasedNow;
    }

    public boolean holding(String id) {
        return capture.equals(id);
    }

    public int dragX() {
        return mouseX - captureX;
    }

    public int dragY() {
        return mouseY - captureY;
    }

    public boolean focused(String id) {
        return focus.equals(id);
    }

    public void focus(String id) {
        focus = id;
    }

    public boolean typing() {
        return focus.startsWith("field:");
    }

    private boolean reach(String id, Rect area) {
        if (!live || !clips.isEmpty() && clips.peek().intersect(area).h() == 0) {
            return false;
        }
        nextOrder.add(id);
        return focus.equals(id);
    }

    private boolean activated(String id, Rect area) {
        boolean focused = reach(id, area);
        return pressed(area, 0) || focused && (take(Keys.ENTER) || take(Keys.PAD_ENTER) || take(Keys.SPACE));
    }

    private void ring(String id, Rect area) {
        if (keyboardFocus && focus.equals(id)) {
            look.outline(this, area.inset(-1), look.focus);
        }
    }

    public void sound() {
        if (prefs.sounds.get()) {
            port.click();
        }
    }

    public void clip(Rect area) {
        Rect next = clips.isEmpty() ? area : clips.peek().intersect(area);
        clips.push(next);
        g.clip(next.x(), next.y(), next.w(), next.h());
    }

    public void unclip() {
        clips.pop();
        g.unclip();
    }

    public void tip(Rect area, String text) {
        if (hover(area)) {
            tip = text;
        }
    }

    private void drawTip() {
        String[] lines = tip.split("\n");
        int w = 0;
        for (String line : lines) {
            w = Math.max(w, g.textWidth(line));
        }
        int h = lines.length * 10 + 6;
        int x = Math.max(2, Math.min(width - w - 10, mouseX + 10));
        int y = mouseY + 14 + h > height ? mouseY - h - 4 : mouseY + 14;
        look.tooltip(this, new Rect(x, y, w + 8, h));
        for (int i = 0; i < lines.length; i++) {
            g.text(lines[i], x + 4, y + 4 + i * 10, i == 0 ? look.tipText : look.tipMuted, false);
        }
    }

    public String fit(String text, int room) {
        if (g.textWidth(text) <= room) {
            return text;
        }
        int dots = g.textWidth("...");
        int end = text.length();
        while (end > 0 && g.textWidth(text.substring(0, end)) + dots > room) {
            end = text.offsetByCodePoints(end, -1);
        }
        return text.substring(0, end).stripTrailing() + "...";
    }

    public void text(String text, int x, int y, int color) {
        g.text(text, x, y, color, false);
    }

    public void text(String text, int x, int y, int room, int color) {
        g.text(fit(text, room), x, y, color, false);
    }

    public void textEnd(String text, int right, int y, int color) {
        g.text(text, right - g.textWidth(text), y, color, false);
    }

    public void textCenter(String text, Rect area, int color) {
        String shown = fit(text, area.w());
        g.text(shown, area.x() + (area.w() - g.textWidth(shown)) / 2, area.y() + (area.h() - 8) / 2 + (area.h() - 8 & 1), color, false);
    }

    private List<int[]> breaks(String text, int room) {
        var lines = new ArrayList<int[]>();
        int start = 0;
        while (true) {
            int stop = text.indexOf('\n', start);
            int end = stop < 0 ? text.length() : stop;
            int from = start;
            while (from < end && g.textWidth(text.substring(from, end)) > room) {
                int next = from;
                int space = -1;
                while (next < end) {
                    int after = text.offsetByCodePoints(next, 1);
                    if (g.textWidth(text.substring(from, after)) > room) {
                        break;
                    }
                    space = text.charAt(next) == ' ' ? after : space;
                    next = after;
                }
                int cut = space > from ? space : Math.max(next, text.offsetByCodePoints(from, 1));
                lines.add(new int[] {from, cut});
                from = cut;
            }
            lines.add(new int[] {from, end});
            if (stop < 0) {
                return lines;
            }
            start = stop + 1;
        }
    }

    public List<String> wrap(String text, int room) {
        return breaks(text, Math.max(8, room)).stream().map(line -> text.substring(line[0], line[1]).stripTrailing()).toList();
    }

    public void fact(Rect area, String label, String value) {
        text(label, area.x(), area.y(), area.w() * 3 / 5, look.muted);
        int from = area.x() + Math.min(g.textWidth(label), area.w() * 3 / 5) + 4;
        String shown = fit(value, area.right() - from - 2);
        int to = area.right() - g.textWidth(shown);
        g.text(shown, to, area.y(), look.text, false);
        for (int x = from + 1; x < to - 4; x += 4) {
            g.fill(x, area.y() + 6, 1, 1, look.line);
        }
    }

    public String fitted(String text, int limit) {
        return text.length() > limit ? text.substring(0, limit) : text;
    }

    public int choice(String id, int right, int y, String label, Tone tone, boolean enabled, Runnable action) {
        return choice(id, right, y, Integer.MAX_VALUE, label, tone, enabled, action);
    }

    public int choice(String id, int right, int y, int widest, String label, Tone tone, boolean enabled, Runnable action) {
        int width = Math.min(widest, g.textWidth(label) + CHOICE_PADDING);
        if (button(id, new Rect(right - width, y, width, 17), label, tone, enabled)) {
            action.run();
        }
        return right - width - 3;
    }

    public int widestChoice(int room, String... labels) {
        int gaps = 3 * (labels.length - 1);
        int needed = gaps;
        for (String label : labels) {
            needed += g.textWidth(label) + CHOICE_PADDING;
        }
        return needed <= room ? room : (room - gaps) / labels.length;
    }

    public boolean area(String name, Rect area, Field field, String hint) {
        String id = "field:" + name;
        boolean focused = reach(id, area);
        String before = field.get();
        int cursor = field.cursor;
        Rect inner = area.inset(5, 4, 9, 4);
        var lines = breaks(before, inner.w());
        int offset = (int) Math.round(scrolls.getOrDefault(id, 0.0));
        if (pressed(inner, 0)) {
            focus = id;
            focused = true;
            field.move(indexAt(field.get(), lines, mouseX - inner.x(), mouseY - inner.y() + offset), false);
            capture = id;
            captureX = mouseX;
            captureY = mouseY;
        } else if (holding(id)) {
            field.move(indexAt(field.get(), lines, mouseX - inner.x(), mouseY - inner.y() + offset), true);
        }
        if (focused) {
            int row = rowOf(lines, field.cursor);
            int column = g.textWidth(field.get().substring(lines.get(row)[0], field.cursor));
            if (take(Keys.UP)) {
                field.move(indexAt(field.get(), lines, column, (row - 1) * 10), false);
            } else if (take(Keys.DOWN)) {
                field.move(indexAt(field.get(), lines, column, (row + 1) * 10), false);
            }
            if (take(Keys.ENTER) || take(Keys.PAD_ENTER)) {
                field.insert("\n");
            }
            edit(field);
        }
        lines = breaks(field.get(), inner.w());
        int row = rowOf(lines, field.cursor);
        if (cursor != field.cursor) {
            double top = scrolls.getOrDefault(id, 0.0);
            scrolls.put(id, Math.max(row * 10 - inner.h() + 10, Math.min(top, row * 10)) * 1.0);
        }
        look.field(this, area, focused, true);
        offset = scrollArea(id, area.inset(1, 2, 1, 2), lines.size() * 10 + 4);
        clip(inner.inset(0, -1, 0, -1));
        if (field.get().isEmpty() && !focused) {
            int y = inner.y();
            for (String line : wrap(hint, inner.w())) {
                g.text(line, inner.x(), y, look.fieldHint, false);
                y += 10;
            }
        }
        int low = Math.min(field.cursor, field.anchor);
        int high = Math.max(field.cursor, field.anchor);
        for (int i = 0; i < lines.size(); i++) {
            int[] line = lines.get(i);
            int y = inner.y() + i * 10 - offset;
            String shown = field.get().substring(line[0], line[1]);
            if (focused && low < high && high > line[0] && low < line[1]) {
                int from = g.textWidth(field.get().substring(line[0], Math.max(low, line[0])));
                int to = g.textWidth(field.get().substring(line[0], Math.min(high, line[1])));
                g.fill(inner.x() + from, y - 1, to - from, 10, 0x803A6EA5);
            }
            g.text(shown, inner.x(), y, look.fieldText, false);
            if (focused && i == row && System.currentTimeMillis() / 500 % 2 == 0) {
                g.fill(inner.x() + g.textWidth(field.get().substring(line[0], field.cursor)), y - 1, 1, 10, look.fieldText);
            }
        }
        unclip();
        return !before.equals(field.get());
    }

    private static int rowOf(List<int[]> lines, int cursor) {
        for (int i = lines.size() - 1; i > 0; i--) {
            if (cursor >= lines.get(i)[0]) {
                return i;
            }
        }
        return 0;
    }

    private int indexAt(String text, List<int[]> lines, int x, int y) {
        int[] line = lines.get(Math.max(0, Math.min(lines.size() - 1, Math.floorDiv(y, 10))));
        int at = line[0];
        while (at < line[1]) {
            int next = text.offsetByCodePoints(at, 1);
            if ((g.textWidth(text.substring(line[0], at)) + g.textWidth(text.substring(line[0], next))) / 2 > x) {
                break;
            }
            at = next;
        }
        return at == line[1] && at > line[0] && at < text.length() && text.charAt(at) != '\n' ? at - 1 : at;
    }
    public int paragraph(String text, int x, int y, int room, int color) {
        for (String line : wrap(text, room)) {
            text(line, x, y, room, color);
            y += 10;
        }
        return y;
    }

    public boolean button(String id, Rect area, String label, Tone tone, boolean enabled) {
        boolean hot = enabled && hover(area);
        look.button(this, area, tone, enabled, hot);
        textCenter(label, area.inset(4, 0, 4, 0), look.buttonText(tone, enabled, hot));
        boolean hit = enabled && activated(id, area);
        ring(id, area);
        if (hit) {
            sound();
        }
        return hit;
    }

    public boolean button(String id, Rect area, String label) {
        return button(id, area, label, Tone.PLAIN, true);
    }

    public boolean iconButton(String id, Rect area, String icon, String hint, boolean active, boolean enabled) {
        boolean hot = enabled && hover(area);
        look.button(this, area, active ? Tone.PRIMARY : Tone.QUIET, enabled, hot);
        Icons.draw(g, icon, area.x() + (area.w() - Icons.SIZE) / 2, area.y() + (area.h() - Icons.SIZE) / 2,
            look.buttonText(active ? Tone.PRIMARY : Tone.QUIET, enabled, hot));
        tip(area, hint);
        boolean hit = enabled && activated(id, area);
        ring(id, area);
        if (hit) {
            sound();
        }
        return hit;
    }

    public boolean toggle(String id, Rect area, String label, boolean value, boolean enabled) {
        boolean hot = enabled && hover(area);
        Rect box = new Rect(area.x(), area.y() + (area.h() - 11) / 2, 11, 11);
        look.checkbox(this, box, value, enabled, hot);
        if (value) {
            Icons.draw(g, "check", box.x() + 1, box.y() + 1, enabled ? look.onAccent : look.muted);
        }
        text(label, area.x() + 16, area.y() + (area.h() - 8) / 2 + 1, area.w() - 16, enabled ? hot ? look.heading : look.text : look.muted);
        boolean hit = enabled && activated(id, area);
        ring(id, area);
        if (hit) {
            sound();
        }
        return hit;
    }

    public double slider(String id, Rect area, double value, double min, double max, double step, String label) {
        double result = value;
        boolean focused = reach(id, area);
        if (grab(id, area, 0)) {
            result = min + (max - min) * Math.max(0, Math.min(1, (mouseX - area.x() - 3) / (double) (area.w() - 6)));
        } else if (focused) {
            result += take(Keys.RIGHT) ? step : take(Keys.LEFT) ? -step : 0;
        }
        result = Math.max(min, Math.min(max, Math.round((result - min) / step) * step + min));
        look.slider(this, area, (result - min) / (max - min), hover(area) || holding(id));
        textCenter(label, area.inset(4, 0, 4, 0), look.heading);
        ring(id, area);
        return result;
    }

    public boolean field(String name, Rect area, Field field, String hint, boolean enabled) {
        String id = "field:" + name;
        boolean focused = enabled && reach(id, area);
        String before = field.get();
        Rect inner = area.inset(4, 0, 4, 0);
        if (enabled && pressed(area, 0)) {
            focus = id;
            focused = true;
            field.move(indexAt(field, mouseX - inner.x()), false);
            capture = id;
            captureX = mouseX;
            captureY = mouseY;
        } else if (holding(id)) {
            field.move(indexAt(field, mouseX - inner.x()), true);
        }
        if (focused) {
            edit(field);
        }
        look.field(this, area, focused, enabled);
        int textY = area.y() + (area.h() - 8) / 2 + (area.h() - 8 & 1);
        clip(inner);
        if (field.get().isEmpty() && !focused) {
            text(hint, inner.x(), textY, inner.w(), look.fieldHint);
        } else {
            follow(field, inner.w());
            if (focused && field.cursor != field.anchor) {
                int from = g.textWidth(field.get().substring(0, Math.min(field.cursor, field.anchor))) - field.scroll;
                int to = g.textWidth(field.get().substring(0, Math.max(field.cursor, field.anchor))) - field.scroll;
                g.fill(inner.x() + from, textY - 1, to - from, 10, 0x803A6EA5);
            }
            g.text(field.get(), inner.x() - field.scroll, textY, enabled ? look.fieldText : look.fieldHint, false);
            if (focused && System.currentTimeMillis() / 500 % 2 == 0) {
                g.fill(inner.x() - field.scroll + g.textWidth(field.get().substring(0, field.cursor)), textY - 1, 1, 10, look.fieldText);
            }
        }
        unclip();
        return !before.equals(field.get());
    }

    private int indexAt(Field field, int x) {
        String text = field.get();
        int at = 0;
        while (at < text.length()) {
            int next = text.offsetByCodePoints(at, 1);
            if ((g.textWidth(text.substring(0, at)) + g.textWidth(text.substring(0, next))) / 2 - field.scroll > x) {
                return at;
            }
            at = next;
        }
        return at;
    }

    private void follow(Field field, int room) {
        int at = g.textWidth(field.get().substring(0, field.cursor));
        field.scroll = Math.max(0, Math.min(Math.max(field.scroll, at - room + 2), at));
    }

    private void edit(Field field) {
        for (KeyPress key : List.copyOf(keys)) {
            boolean shift = (key.modifiers & Keys.SHIFT) != 0;
            boolean word = Keys.command(key.modifiers);
            boolean used = true;
            switch (key.code) {
                case Keys.BACKSPACE -> field.erase(false, word);
                case Keys.DELETE -> field.erase(true, word);
                case Keys.LEFT -> field.move(field.step(-1, word), shift);
                case Keys.RIGHT -> field.move(field.step(1, word), shift);
                case Keys.HOME -> field.move(0, shift);
                case Keys.END -> field.move(field.get().length(), shift);
                default -> used = word && shortcut(field, key.code);
            }
            if (used) {
                keys.remove(key);
            }
        }
        if (typed.length() > 0) {
            field.insert(typed.toString());
            typed.setLength(0);
        }
    }

    private boolean shortcut(Field field, int code) {
        switch (code) {
            case Keys.A -> {
                field.move(0, false);
                field.move(field.get().length(), true);
            }
            case Keys.C -> port.clipboard(field.selected());
            case Keys.X -> {
                port.clipboard(field.selected());
                if (field.cursor != field.anchor) {
                    field.erase(false, false);
                }
            }
            case Keys.V -> field.insert(port.clipboard());
            default -> {
                return false;
            }
        }
        return true;
    }

    public static int across(Rect list, int content) {
        return list.w() - (content > list.h() ? 5 : 0);
    }

    public int scrollArea(String id, Rect area, int content) {
        int limit = Math.max(0, content - area.h());
        double offset = Math.min(limit, scrolls.getOrDefault(id, 0.0));
        offset -= wheel(area) * SCROLL_STEP;
        if (limit > 0) {
            Rect track = new Rect(area.right() - 4, area.y(), 4, area.h());
            int thumb = Math.max(12, area.h() * area.h() / content);
            String handle = "scroll:" + id;
            if (pressed(track, 0)) {
                captureScroll = offset;
            }
            if (grab(handle, track, 0)) {
                offset = captureScroll + dragY() * (double) limit / Math.max(1, area.h() - thumb);
            }
            offset = Math.max(0, Math.min(limit, offset));
            look.scrollbar(this, track, new Rect(track.x(), track.y() + (int) ((area.h() - thumb) * offset / limit), 4, thumb));
        }
        offset = Math.max(0, Math.min(limit, offset));
        scrolls.put(id, offset);
        return (int) Math.round(offset);
    }

    public void meter(Rect area, int value, int limit, int color) {
        g.fill(area.x(), area.y(), area.w(), area.h(), look.track);
        int filled = limit <= 0 ? 0 : (int) Math.min(area.w(), Math.round(area.w() * (double) value / limit));
        g.fill(area.x(), area.y(), value > 0 ? Math.max(1, filled) : 0, area.h(), color);
    }

    public void flag(String texture, Rect area, boolean waving) {
        if (!waving || !prefs.motion.get()) {
            g.image(texture, area.x(), area.y(), area.w(), area.h(), 0, 0, 1, 1, 0xFFFFFFFF);
            return;
        }
        double time = System.currentTimeMillis() % 100_000 / 420.0;
        int strips = Math.min(32, area.w());
        for (int i = 0; i < strips; i++) {
            int x0 = area.x() + area.w() * i / strips;
            int x1 = area.x() + area.w() * (i + 1) / strips;
            double reach = i / (double) strips;
            int lift = (int) Math.round(Math.sin(time - reach * 6) * reach * Math.max(1, area.h() / 18.0));
            double slope = Math.cos(time - reach * 6) * reach;
            int light = 235 + (int) (slope * 20);
            int tint = 0xFF000000 | light << 16 | light << 8 | light;
            g.image(texture, x0, area.y() + lift, x1 - x0, area.h(), i / (float) strips, 0, (i + 1) / (float) strips, 1, tint);
        }
    }
}
