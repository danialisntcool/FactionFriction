package me.danialisntcool.factionfriction.core.ui;

import me.danialisntcool.factionfriction.core.client.ClientState;
import me.danialisntcool.factionfriction.core.flag.Easel;
import me.danialisntcool.factionfriction.core.flag.Emblems;
import me.danialisntcool.factionfriction.core.flag.Layouts;
import me.danialisntcool.factionfriction.core.flag.PictureImport;
import me.danialisntcool.factionfriction.core.flag.Tool;
import me.danialisntcool.factionfriction.core.model.FlagArt;
import me.danialisntcool.factionfriction.core.model.Tint;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class FlagStudio extends View {
    private static final String TEXTURE = "studio";
    private static final String PREVIEW = "studio_import";
    private static final int RECENT = 16;
    private static final int[] SHORTCUTS = {'B', 'E', 'G', 'L', 'R', 'O', 'D', 'S', 'H', 'I', 'M', 'K', 'T'};

    private final ClientState state;
    private final Easel easel;
    private final int faction;
    private final String name;
    private final View parent;
    private final Consumer<int[]> save;
    private final int[] original;
    private final ColorPicker picker = new ColorPicker("studio");
    private final Field letters = new Field(8, "FF", c -> c < 128 && Character.isLetterOrDigit(c) || c == ' ');
    private Tool tool = Tool.PENCIL;
    private int primary;
    private int secondary = 0xF3EAD3;
    private int emblem;
    private int scale = 150;
    private int startX;
    private int startY;
    private int lastX;
    private int lastY;
    private boolean drawing;
    private boolean right;
    private long uploaded = -1;
    private int[] copied;
    private CompletableFuture<PictureImport> loading;
    private String problem;

    public FlagStudio(ClientState state, int[] art, int faction, String name, View parent, Consumer<int[]> save) {
        this.state = state;
        this.easel = new Easel(art);
        this.original = art.clone();
        this.faction = faction;
        this.name = name;
        this.parent = parent;
        this.save = save;
        this.primary = faction;
    }

    public void pick() {
        state.port.pickImage(this::load);
    }

    private void load(Path file) {
        problem = null;
        loading = CompletableFuture.supplyAsync(() -> {
            try {
                return PictureImport.read(file);
            } catch (IOException failed) {
                throw new UncheckedIOException(failed);
            }
        });
    }

    @Override
    public void dropped(List<Path> files) {
        if (!files.isEmpty()) {
            load(files.get(0));
        }
    }

    @Override
    public boolean fullScreen() {
        return true;
    }

    @Override
    public boolean escape(Ui ui) {
        if (easel.lifted() || easel.selection != null) {
            easel.settle();
            easel.selection = null;
            return true;
        }
        leave(ui);
        return true;
    }

    private void leave(Ui ui) {
        easel.settle();
        if (java.util.Arrays.equals(original, easel.pixels())) {
            state.port.show(parent);
        } else {
            Dialogs.confirm(ui, ui.t("flag.discard_title"), ui.t("flag.discard_detail"), ui.t("action.discard"), true, faction,
                () -> state.port.show(parent));
        }
    }

    @Override
    public void closed() {
        state.port.dropTexture(TEXTURE);
        state.port.dropTexture(PREVIEW);
    }

    @Override
    public void draw(Ui ui) {
        if (uploaded != easel.revision()) {
            uploaded = easel.revision();
            state.port.texture(TEXTURE, FlagArt.SIZE, FlagArt.SIZE, easel.composed());
        }
        ui.g.fill(0, 0, ui.width, ui.height, 0xD00B0A09);
        int w = Math.min(560, ui.width - 12);
        int h = Math.min(350, ui.height - 12);
        Rect area = ui.look.desk(ui, new Rect(0, 0, ui.width, ui.height).center(w, h), faction);
        shortcuts(ui);
        bar(ui, area.top(18));
        Rect work = area.below(28);
        int left = 70;
        int side = Math.max(106, Math.min(162, area.w() - left - Look.GAP * 2 - Math.min(work.h(), 320)));
        Rect tools = work.left(left);
        Rect colors = work.end(side);
        Rect easel = work.inset(left + Look.GAP, 0, side + Look.GAP, 0);
        ui.look.panel(ui, tools);
        ui.look.panel(ui, colors);
        ui.look.panel(ui, easel);
        tools(ui, tools.inset(6));
        colors(ui, colors.inset(7));
        canvas(ui, easel.inset(5));
        if (loading != null && loading.isDone()) {
            finishLoading(ui);
        }
    }

    private void finishLoading(Ui ui) {
        var done = loading;
        loading = null;
        try {
            importer(ui, done.join());
        } catch (java.util.concurrent.CompletionException failed) {
            problem = ui.t("import.failed");
        }
    }

    private void bar(Ui ui, Rect area) {
        int x = area.x();
        x = action(ui, x, area, "undo", easel.canUndo(), easel::undo);
        x = action(ui, x, area, "redo", easel.canRedo(), easel::redo) + 4;
        x = action(ui, x, area, "flipx", true, easel::flipX);
        x = action(ui, x, area, "flipy", true, easel::flipY);
        x = action(ui, x, area, "rotate", true, easel::rotate);
        x = action(ui, x, area, "trash", true, easel::eraseSelection) + 4;
        x = action(ui, x, area, "layout", true, () -> layouts(ui));
        x = action(ui, x, area, "picture", loading == null, this::pick);
        if (ui.iconButton("studio:grid", new Rect(x, area.y(), 18, 18), "grid", ui.t("studio.grid"), ui.prefs.flagGrid.get(), true)) {
            ui.prefs.flagGrid.accept(Boolean.toString(!ui.prefs.flagGrid.get()));
            ui.port.savePrefs();
        }
        Rect buttons = area.end(116);
        if (ui.button("studio:cancel", buttons.column(0, 2, 4), ui.t("action.cancel"))) {
            leave(ui);
        }
        if (ui.button("studio:save", buttons.column(1, 2, 4), ui.t("action.save"), Ui.Tone.PRIMARY, true)) {
            easel.settle();
            save.accept(easel.pixels().clone());
            state.port.show(parent);
        }
    }

    private int action(Ui ui, int x, Rect area, String icon, boolean enabled, Runnable run) {
        if (ui.iconButton("studio:" + icon, new Rect(x, area.y(), 18, 18), icon, ui.t("studio." + icon), false, enabled)) {
            run.run();
        }
        return x + 20;
    }

    private void tools(Ui ui, Rect area) {
        Tool[] all = Tool.values();
        for (int i = 0; i < all.length; i++) {
            Rect cell = new Rect(area.x() + i % 3 * 20, area.y() + i / 3 * 20, 18, 18);
            String hint = ui.t("tool." + all[i].key()) + " (" + (char) SHORTCUTS[i] + ")\n" + ui.t("tool." + all[i].key() + ".detail");
            if (ui.iconButton("tool:" + all[i], cell, all[i].key(), hint, tool == all[i], true)) {
                select(all[i]);
            }
        }
        int y = area.y() + (all.length + 2) / 3 * 20 + 4;
        if (ui.iconButton("studio:mirrorx", new Rect(area.x(), y, 18, 18), "mirrorx", ui.t("studio.mirrorx"), easel.mirrorX, true)) {
            easel.mirrorX = !easel.mirrorX;
        }
        if (ui.iconButton("studio:mirrory", new Rect(area.x() + 20, y, 18, 18), "mirrory", ui.t("studio.mirrory"), easel.mirrorY, true)) {
            easel.mirrorY = !easel.mirrorY;
        }
        boolean gradient = tool == Tool.GRADIENT;
        if (gradient) {
            if (ui.iconButton("studio:dither", new Rect(area.x() + 40, y, 18, 18), "dither", ui.t("studio.dither"), easel.dithered, true)) {
                easel.dithered = !easel.dithered;
            }
        } else if (ui.iconButton("studio:solid", new Rect(area.x() + 40, y, 18, 18), "solid", ui.t("studio.solid"), easel.filled,
            tool == Tool.RECTANGLE || tool == Tool.ELLIPSE)) {
            easel.filled = !easel.filled;
        }
        y += 24;
        if (tool.sized) {
            easel.size = (int) ui.slider("studio:size", new Rect(area.x(), y, 58, 14), easel.size, 1, 8, 1, ui.t("studio.size", easel.size));
        } else if (tool == Tool.EMBLEM || tool == Tool.LETTERS) {
            scale = (int) ui.slider("studio:scale", new Rect(area.x(), y, 58, 14), scale, 50, 250, 10, scale + "%");
            y += 18;
            if (tool == Tool.LETTERS) {
                ui.field("studio:letters", new Rect(area.x(), y, 58, 16), letters, ui.t("studio.letters"), true);
            } else {
                emblems(ui, new Rect(area.x(), y, 58, area.bottom() - y));
            }
        }
    }

    private void emblems(Ui ui, Rect area) {
        List<String> names = Emblems.names();
        int offset = ui.scrollArea("emblems", area, (names.size() + 1) / 2 * 27);
        ui.clip(area);
        for (int i = 0; i < names.size(); i++) {
            Rect cell = new Rect(area.x() + i % 2 * 27, area.y() + i / 2 * 27 - offset, 25, 25);
            if (cell.bottom() < area.y() || cell.y() > area.bottom()) {
                continue;
            }
            ui.look.button(ui, cell, emblem == i ? Ui.Tone.PRIMARY : Ui.Tone.QUIET, true, ui.hover(cell));
            int ink = ui.look.buttonText(emblem == i ? Ui.Tone.PRIMARY : Ui.Tone.QUIET, true, false);
            mask(ui, Emblems.shape(names.get(i), 100), cell.x() + 12, cell.y() + 12, 1, ink);
            ui.tip(cell, ui.t("emblem." + names.get(i)));
            if (ui.pressed(cell, 0)) {
                emblem = i;
                ui.sound();
            }
        }
        ui.unclip();
    }

    private static void mask(Ui ui, boolean[][] mask, int centerX, int centerY, int pixel, int color) {
        int top = centerY - mask.length / 2 * pixel;
        for (int y = 0; y < mask.length; y++) {
            int left = centerX - mask[y].length / 2 * pixel;
            for (int x = 0; x < mask[y].length; x++) {
                int from = x;
                while (x < mask[y].length && mask[y][x]) {
                    x++;
                }
                if (x > from) {
                    ui.g.fill(left + from * pixel, top + y * pixel, (x - from) * pixel, pixel, color);
                }
            }
        }
    }

    private void select(Tool next) {
        if (next != Tool.SELECT) {
            easel.settle();
        }
        tool = next;
    }

    private void colors(Ui ui, Rect area) {
        int square = Math.max(44, Math.min(84, area.h() - 134));
        int next = picker.draw(ui, area, primary, square);
        primary = next;
        int y = area.y() + picker.height(area.w(), square) + 4;
        Rect second = new Rect(area.x(), y, 16, 16);
        ui.g.fill(second.x(), second.y(), 16, 16, 0xFF000000 | secondary);
        ui.look.outline(ui, second, ui.look.line);
        ui.tip(second, ui.t("studio.second"));
        if (ui.pressed(second, 0) || ui.iconButton("studio:swap", new Rect(area.x() + 20, y, 16, 16), "swap", ui.t("studio.swap") + " (X)", false, true)) {
            swap();
        }
        List<String> recent = ui.prefs.recentColors.get();
        int columns = Math.max(1, (area.w() - 40) / 10);
        for (int i = 0; i < Math.min(recent.size(), columns * 2 > RECENT ? RECENT : columns); i++) {
            Rect swatch = new Rect(area.x() + 40 + i % columns * 10, y + i / columns * 9, 9, 8);
            if (swatch.right() > area.right()) {
                break;
            }
            int color = Integer.parseInt(recent.get(i), 16);
            ui.g.fill(swatch.x(), swatch.y(), 9, 8, 0xFF000000 | color);
            if (ui.pressed(swatch, 0)) {
                primary = color;
            }
        }
        y += 22;
        int room = area.bottom() - y;
        if (room >= 26) {
            int size = Math.min(room - 2, area.w() / 2);
            ui.flag(TEXTURE, new Rect(area.x(), y, size, size), true);
            int x = area.x() + size + 6;
            ui.g.fill(x, y, area.right() - x, 14, 0xFF16181A);
            ui.flag(TEXTURE, new Rect(x + 3, y + 3, 8, 8), false);
            ui.g.text(ui.fit(name.isEmpty() ? ui.t("studio.sample") : name, area.right() - x - 17), x + 14, y + 3, 0xFF000000 | Tint.legible(faction), false);
            if (room >= 40) {
                ui.text(problem != null ? problem : loading != null ? ui.t("import.loading") : ui.t("studio.preview"), x, y + 18,
                    area.right() - x, problem != null ? ui.look.bad : ui.look.muted);
            }
        }
    }

    private void swap() {
        int held = primary;
        primary = secondary;
        secondary = held;
    }

    private void remember(int color) {
        var recent = new ArrayList<>(state.prefs.recentColors.get());
        String hex = String.format("%06X", color & 0xFFFFFF);
        if (!recent.isEmpty() && recent.get(0).equals(hex)) {
            return;
        }
        recent.remove(hex);
        recent.add(0, hex);
        state.prefs.recentColors.accept(String.join("\n", recent.subList(0, Math.min(RECENT, recent.size()))));
        state.port.savePrefs();
    }

    private void canvas(Ui ui, Rect area) {
        int pixel = Math.max(4, Math.min(area.w(), area.h()) / Easel.SIZE);
        Rect board = new Rect(area.x() + (area.w() - pixel * Easel.SIZE) / 2, area.y() + Math.max(0, (area.h() - pixel * Easel.SIZE) / 2),
            pixel * Easel.SIZE, pixel * Easel.SIZE);
        ui.g.fill(board.x() - 2, board.y() - 2, board.w() + 4, board.h() + 4, 0xFF2B2723);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                ui.g.fill(board.x() + x * pixel * 2, board.y() + y * pixel * 2, pixel * 2, pixel * 2, (x + y & 1) == 0 ? 0xFFB7B3AB : 0xFF9C978E);
            }
        }
        ui.g.image(TEXTURE, board.x(), board.y(), board.w(), board.h(), 0, 0, 1, 1, 0xFFFFFFFF);
        if (ui.prefs.flagGrid.get() && pixel >= 5) {
            for (int i = 1; i < Easel.SIZE; i++) {
                int tint = i % 16 == 0 ? 0x70000000 : i % 8 == 0 ? 0x48000000 : 0x20000000;
                ui.g.fill(board.x() + i * pixel, board.y(), 1, board.h(), tint);
                ui.g.fill(board.x(), board.y() + i * pixel, board.w(), 1, tint);
            }
        }
        if (easel.mirrorX) {
            ui.g.fill(board.x() + board.w() / 2, board.y(), 1, board.h(), 0xFFE0453A);
        }
        if (easel.mirrorY) {
            ui.g.fill(board.x(), board.y() + board.h() / 2, board.w(), 1, 0xFFE0453A);
        }
        int x = Math.floorDiv(ui.mouseX - board.x(), pixel);
        int y = Math.floorDiv(ui.mouseY - board.y(), pixel);
        stroke(ui, board, x, y);
        ui.clip(board);
        Easel.Area chosen = easel.shownSelection();
        if (chosen != null) {
            Rect frame = new Rect(board.x() + chosen.x0() * pixel, board.y() + chosen.y0() * pixel, chosen.width() * pixel, chosen.height() * pixel);
            ui.look.outline(ui, frame, 0xFF000000);
            ui.look.outline(ui, frame.inset(1), 0xFFFFFFFF);
        }
        if (ui.hover(board) || drawing) {
            hint(ui, board, x, y, pixel);
        }
        ui.unclip();
    }

    private void hint(Ui ui, Rect board, int x, int y, int pixel) {
        if (tool == Tool.EMBLEM || tool == Tool.LETTERS) {
            mask(ui, stampMask(), board.x() + x * pixel, board.y() + y * pixel, pixel, 0xB0000000 | primary);
            return;
        }
        int size = tool.sized && tool != Tool.RECTANGLE && tool != Tool.ELLIPSE ? easel.size : 1;
        int start = -(size - 1) / 2;
        ui.look.outline(ui, new Rect(board.x() + (x + start) * pixel, board.y() + (y + start) * pixel, size * pixel + 1, size * pixel + 1), 0xFFFFFFFF);
    }

    private boolean[][] stampMask() {
        if (tool == Tool.LETTERS) {
            return Emblems.letters(letters.get().isBlank() ? " " : letters.get(), Math.max(100, scale / 100 * 100));
        }
        return Emblems.shape(Emblems.names().get(emblem), scale);
    }

    private void stroke(Ui ui, Rect board, int x, int y) {
        boolean begin = ui.grab("canvas", board, 0) && !drawing || ui.grab("canvas", board, 1) && !drawing;
        if (begin) {
            right = ui.pressed1();
            drawing = true;
            startX = x;
            startY = y;
            lastX = x;
            lastY = y;
            press(ui, x, y);
        } else if (drawing && ui.holding("canvas")) {
            drag(ui, x, y);
        }
        if (drawing && (ui.dropped("canvas") || !ui.holding("canvas"))) {
            drawing = false;
            if (tool == Tool.SELECT) {
                return;
            }
            easel.commit();
        }
    }

    private int ink() {
        return tool == Tool.ERASER ? 0 : 0xFF000000 | (right ? secondary : primary);
    }

    private void press(Ui ui, int x, int y) {
        if (tool == Tool.PICKER || (ui.modifiers & 4) != 0) {
            int color = easel.at(x, y);
            if (color != 0) {
                if (right) {
                    secondary = color & 0xFFFFFF;
                } else {
                    primary = color & 0xFFFFFF;
                }
            }
            return;
        }
        if (tool == Tool.SELECT) {
            Easel.Area area = easel.shownSelection();
            if (area != null && area.contains(x, y)) {
                easel.lift();
            } else {
                easel.settle();
                easel.selection = Easel.Area.of(x, y, x, y);
            }
            return;
        }
        if (tool != Tool.ERASER) {
            remember(ink());
        }
        easel.begin();
        switch (tool) {
            case PENCIL, ERASER -> easel.dab(x, y, ink());
            case SPRAY -> easel.spray(x, y, ink());
            case FILL -> easel.fill(x, y, ink());
            case REPLACE -> easel.replaceColor(easel.at(x, y), ink());
            case EMBLEM, LETTERS -> easel.stamp(stampMask(), x, y, ink());
            default -> drag(ui, x, y);
        }
    }

    private void drag(Ui ui, int x, int y) {
        if (tool == Tool.SPRAY) {
            easel.spray(x, y, ink());
        }
        if (x == lastX && y == lastY && !tool.shape()) {
            return;
        }
        switch (tool) {
            case PENCIL, ERASER -> easel.line(lastX, lastY, x, y, ink());
            case SELECT -> {
                if (easel.lifted()) {
                    easel.drift(x - lastX, y - lastY);
                } else {
                    easel.selection = Easel.Area.of(startX, startY, x, y);
                }
            }
            case LINE, RECTANGLE, ELLIPSE, GRADIENT -> {
                int endX = x;
                int endY = y;
                if ((ui.modifiers & Keys.SHIFT) != 0) {
                    int reach = Math.max(Math.abs(x - startX), Math.abs(y - startY));
                    boolean flat = tool == Tool.LINE || tool == Tool.GRADIENT;
                    boolean alongX = Math.abs(x - startX) > Math.abs(y - startY) * 2;
                    boolean alongY = Math.abs(y - startY) > Math.abs(x - startX) * 2;
                    endX = flat && alongY ? startX : startX + (x < startX ? -reach : reach);
                    endY = flat && alongX ? startY : startY + (y < startY ? -reach : reach);
                }
                easel.restart();
                int first = ink();
                int other = 0xFF000000 | (right ? primary : secondary);
                switch (tool) {
                    case LINE -> easel.line(startX, startY, endX, endY, first);
                    case RECTANGLE -> easel.rectangle(startX, startY, endX, endY, first);
                    case ELLIPSE -> easel.ellipse(startX, startY, endX, endY, first);
                    default -> easel.gradient(startX, startY, endX, endY, first, other);
                }
            }
            default -> {
            }
        }
        lastX = x;
        lastY = y;
    }

    private void shortcuts(Ui ui) {
        if (ui.typing() || drawing) {
            return;
        }
        if (ui.takeCommand(Keys.Z)) {
            if ((ui.modifiers & Keys.SHIFT) != 0) {
                easel.redo();
            } else {
                easel.undo();
            }
        }
        if (ui.takeCommand(Keys.Y)) {
            easel.redo();
        }
        if (ui.takeCommand(Keys.C)) {
            copied = easel.copySelection();
        }
        if (ui.takeCommand(Keys.V) && copied != null) {
            tool = Tool.SELECT;
            easel.pasteFloating(copied);
        }
        if (ui.takeCommand(Keys.A)) {
            tool = Tool.SELECT;
            easel.selection = new Easel.Area(0, 0, Easel.SIZE - 1, Easel.SIZE - 1);
        }
        if (ui.take(Keys.DELETE) || ui.take(Keys.BACKSPACE)) {
            easel.eraseSelection();
        }
        if (ui.take(Keys.X)) {
            swap();
        }
        nudge(ui, Keys.LEFT, -1, 0);
        nudge(ui, Keys.RIGHT, 1, 0);
        nudge(ui, Keys.UP, 0, -1);
        nudge(ui, Keys.DOWN, 0, 1);
        for (int i = 0; i < SHORTCUTS.length; i++) {
            if (ui.take(SHORTCUTS[i])) {
                select(Tool.values()[i]);
            }
        }
    }

    private void nudge(Ui ui, int key, int dx, int dy) {
        if (ui.take(key)) {
            if (easel.lifted()) {
                easel.drift(dx, dy);
            } else {
                easel.shift(dx, dy);
            }
        }
    }

    private void layouts(Ui ui) {
        int[] third = {0x1D1D21};
        ui.open(u -> {
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(224, 214), faction);
            u.text(u.t("layouts.title"), area.x(), area.y() + 1, area.w(), u.look.heading);
            Layouts[] all = Layouts.values();
            for (int i = 0; i < all.length; i++) {
                Rect cell = new Rect(area.x() + i % 4 * 52, area.y() + 16 + i / 4 * 38, 50, 36);
                u.look.button(u, cell, Ui.Tone.QUIET, true, u.hover(cell));
                int[] art = all[i].paint(primary, secondary, third[0]);
                for (int y = 0; y < 32; y += 2) {
                    int from = 0;
                    for (int x = 2; x <= 32; x += 2) {
                        if (x == 32 || art[y * 32 + x] != art[y * 32 + from]) {
                            u.g.fill(cell.x() + 9 + from, cell.y() + 2 + y, x - from, 2, art[y * 32 + from]);
                            from = x;
                        }
                    }
                }
                u.tip(cell, u.t("layouts." + all[i].key()));
                if (u.pressed(cell, 0)) {
                    easel.replaceAll(art);
                    u.sound();
                    u.dismiss();
                }
            }
            Rect base = area.base(18);
            u.text(u.t("layouts.third"), base.x(), base.y() + 5, u.look.text);
            int x = base.x() + u.g.textWidth(u.t("layouts.third")) + 6;
            u.g.fill(x, base.y() + 1, 16, 16, 0xFF000000 | third[0]);
            if (u.iconButton("layouts:swap", new Rect(x + 20, base.y(), 18, 18), "swap", u.t("layouts.use_first"), false, true)) {
                third[0] = primary;
            }
            if (u.button("layouts:close", base.end(60), u.t("action.cancel"))) {
                u.dismiss();
            }
        });
    }

    private void importer(Ui ui, PictureImport picture) {
        int[][] rendered = {null};
        double[] from = new double[2];
        ui.open(u -> {
            if (rendered[0] == null) {
                rendered[0] = picture.render();
                state.port.texture(PREVIEW, FlagArt.SIZE, FlagArt.SIZE, rendered[0]);
            }
            Rect area = u.look.sheet(u, new Rect(0, 0, u.width, u.height).center(292, 196), faction);
            u.text(u.t("import.title"), area.x(), area.y() + 1, area.w(), u.look.heading);
            Rect board = new Rect(area.x(), area.y() + 16, 128, 128);
            u.g.fill(board.x() - 1, board.y() - 1, 130, 130, 0xFF2B2723);
            u.g.fill(board.x(), board.y(), 128, 128, 0xFFA9A59D);
            u.g.image(PREVIEW, board.x(), board.y(), 128, 128, 0, 0, 1, 1, 0xFFFFFFFF);
            u.tip(board, u.t("import.drag"));
            if (u.pressed(board, 0)) {
                from[0] = picture.panX;
                from[1] = picture.panY;
            }
            boolean changed = false;
            if (u.grab("import:pan", board, 0) && (u.dragX() != 0 || u.dragY() != 0)) {
                picture.panX = from[0] + u.dragX() / 4.0;
                picture.panY = from[1] + u.dragY() / 4.0;
                changed = true;
            }
            double zoom = Math.max(0.25, Math.min(8, picture.zoom * Math.pow(1.1, u.wheel(board))));
            Rect side = area.inset(140, 16, 0, 0);
            if (u.button("import:fit", side.row(0, 16, 6), u.t("import.fit." + picture.fit.name().toLowerCase(Locale.ROOT)), Ui.Tone.PLAIN, true)) {
                var fits = PictureImport.Fit.values();
                picture.fit = fits[(picture.fit.ordinal() + 1) % fits.length];
                changed = true;
            }
            zoom = u.slider("import:zoom", side.row(1, 16, 6), zoom, 0.25, 8, 0.05, u.t("import.zoom", Math.round(zoom * 100)));
            int colors = (int) u.slider("import:colors", side.row(2, 16, 6), picture.colors, 2, PictureImport.FULL_COLOR, 1,
                picture.colors >= PictureImport.FULL_COLOR ? u.t("import.all_colors") : u.t("import.colors", picture.colors));
            if (u.toggle("import:smooth", side.row(3, 16, 6), u.t("import.smooth"), picture.smooth, true)) {
                picture.smooth = !picture.smooth;
                changed = true;
            }
            if (u.toggle("import:dither", side.row(4, 16, 6), u.t("import.dither"), picture.dither, picture.colors < PictureImport.FULL_COLOR)) {
                picture.dither = !picture.dither;
                changed = true;
            }
            changed |= zoom != picture.zoom || colors != picture.colors;
            picture.zoom = zoom;
            picture.colors = colors;
            if (changed) {
                rendered[0] = null;
            }
            Rect actions = area.base(18).end(136);
            if (u.button("import:cancel", actions.column(0, 2, 4), u.t("action.cancel"))) {
                u.dismiss();
            }
            if (u.button("import:use", actions.column(1, 2, 4), u.t("action.use"), Ui.Tone.PRIMARY, !changed)) {
                easel.replaceAll(rendered[0]);
                u.dismiss();
            }
        });
    }
}
