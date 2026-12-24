package me.danialisntcool.factionfriction.core.flag;

import me.danialisntcool.factionfriction.core.model.FlagArt;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Random;
import java.util.function.IntUnaryOperator;

public final class Easel {
    public static final int SIZE = FlagArt.SIZE;
    private static final int HISTORY = 100;
    private static final int[][] BAYER = {{0, 8, 2, 10}, {12, 4, 14, 6}, {3, 11, 1, 9}, {15, 7, 13, 5}};

    public record Area(int x0, int y0, int x1, int y1) {
        public static Area of(int ax, int ay, int bx, int by) {
            return new Area(clamp(Math.min(ax, bx)), clamp(Math.min(ay, by)), clamp(Math.max(ax, bx)), clamp(Math.max(ay, by)));
        }

        private static int clamp(int value) {
            return Math.max(0, Math.min(SIZE - 1, value));
        }

        public int width() {
            return x1 - x0 + 1;
        }

        public int height() {
            return y1 - y0 + 1;
        }

        public boolean contains(int x, int y) {
            return x >= x0 && x <= x1 && y >= y0 && y <= y1;
        }
    }

    private final Deque<int[]> undo = new ArrayDeque<>();
    private final Deque<int[]> redo = new ArrayDeque<>();
    private final Random random = new Random();
    private int[] pixels;
    private int[] before;
    private long revision;

    public boolean mirrorX;
    public boolean mirrorY;
    public int size = 1;
    public boolean filled;
    public boolean dithered;
    public Area selection;
    private int[] floating;
    private int floatX;
    private int floatY;
    private int floatWidth;

    public Easel(int[] art) {
        pixels = art.clone();
    }

    public int[] pixels() {
        return pixels;
    }

    public long revision() {
        return revision;
    }

    public int at(int x, int y) {
        return inside(x, y) ? pixels[y * SIZE + x] : 0;
    }

    public static boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE;
    }

    public void begin() {
        if (before == null) {
            before = pixels.clone();
        }
    }

    public void commit() {
        if (before != null && !Arrays.equals(before, pixels)) {
            undo.push(before);
            while (undo.size() > HISTORY) {
                undo.removeLast();
            }
            redo.clear();
        }
        before = null;
    }

    public void restart() {
        if (before != null) {
            System.arraycopy(before, 0, pixels, 0, pixels.length);
            revision++;
        }
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void undo() {
        settle();
        if (!undo.isEmpty()) {
            redo.push(pixels);
            pixels = undo.pop();
            revision++;
        }
    }

    public void redo() {
        settle();
        if (!redo.isEmpty()) {
            undo.push(pixels);
            pixels = redo.pop();
            revision++;
        }
    }

    public void replaceAll(int[] art) {
        settle();
        begin();
        pixels = art.clone();
        revision++;
        commit();
    }

    private void put(int x, int y, int color) {
        plot(x, y, color);
        if (mirrorX) {
            plot(SIZE - 1 - x, y, color);
        }
        if (mirrorY) {
            plot(x, SIZE - 1 - y, color);
        }
        if (mirrorX && mirrorY) {
            plot(SIZE - 1 - x, SIZE - 1 - y, color);
        }
    }

    private void plot(int x, int y, int color) {
        if (inside(x, y) && (selection == null || selection.contains(x, y)) && pixels[y * SIZE + x] != color) {
            pixels[y * SIZE + x] = color;
            revision++;
        }
    }

    public void dab(int x, int y, int color) {
        int start = -(size - 1) / 2;
        for (int dy = 0; dy < size; dy++) {
            for (int dx = 0; dx < size; dx++) {
                if (size > 3 && (dx == 0 || dx == size - 1) && (dy == 0 || dy == size - 1)) {
                    continue;
                }
                put(x + start + dx, y + start + dy, color);
            }
        }
    }

    public void line(int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int stepX = x0 < x1 ? 1 : -1;
        int stepY = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        int x = x0;
        int y = y0;
        while (true) {
            dab(x, y, color);
            if (x == x1 && y == y1) {
                return;
            }
            int doubled = error * 2;
            if (doubled >= dy) {
                error += dy;
                x += stepX;
            }
            if (doubled <= dx) {
                error += dx;
                y += stepY;
            }
        }
    }

    public void spray(int x, int y, int color) {
        int radius = size + 1;
        for (int i = 0; i < size + 1; i++) {
            int dx = random.nextInt(radius * 2 + 1) - radius;
            int dy = random.nextInt(radius * 2 + 1) - radius;
            if (dx * dx + dy * dy <= radius * radius) {
                put(x + dx, y + dy, color);
            }
        }
    }

    public void rectangle(int ax, int ay, int bx, int by, int color) {
        int x0 = Math.min(ax, bx);
        int x1 = Math.max(ax, bx);
        int y0 = Math.min(ay, by);
        int y1 = Math.max(ay, by);
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (filled || x < x0 + size || x > x1 - size || y < y0 + size || y > y1 - size) {
                    put(x, y, color);
                }
            }
        }
    }

    public void ellipse(int ax, int ay, int bx, int by, int color) {
        int x0 = Math.min(ax, bx);
        int x1 = Math.max(ax, bx);
        int y0 = Math.min(ay, by);
        int y1 = Math.max(ay, by);
        double radiusX = (x1 - x0 + 1) / 2.0;
        double radiusY = (y1 - y0 + 1) / 2.0;
        double centerX = (x0 + x1) / 2.0;
        double centerY = (y0 + y1) / 2.0;
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (within(x - centerX, y - centerY, radiusX, radiusY)
                    && (filled || !within(x - centerX, y - centerY, radiusX - size, radiusY - size))) {
                    put(x, y, color);
                }
            }
        }
    }

    private static boolean within(double dx, double dy, double radiusX, double radiusY) {
        return radiusX > 0 && radiusY > 0 && dx * dx / (radiusX * radiusX) + dy * dy / (radiusY * radiusY) <= 1.0;
    }

    public void gradient(int x0, int y0, int x1, int y1, int from, int to) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double length = dx * dx + dy * dy;
        if (length == 0) {
            return;
        }
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                double t = Math.max(0, Math.min(1, ((x - x0) * dx + (y - y0) * dy) / length));
                plot(x, y, dithered ? t * 16 > BAYER[y & 3][x & 3] + 0.5 ? to : from : mix(from, to, t));
            }
        }
    }

    public static int mix(int from, int to, double t) {
        int r = (int) Math.round((from >> 16 & 255) * (1 - t) + (to >> 16 & 255) * t);
        int g = (int) Math.round((from >> 8 & 255) * (1 - t) + (to >> 8 & 255) * t);
        int b = (int) Math.round((from & 255) * (1 - t) + (to & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    public void fill(int x, int y, int color) {
        if (!inside(x, y)) {
            return;
        }
        flood(x, y, color);
        if (mirrorX) {
            flood(SIZE - 1 - x, y, color);
        }
        if (mirrorY) {
            flood(x, SIZE - 1 - y, color);
        }
        if (mirrorX && mirrorY) {
            flood(SIZE - 1 - x, SIZE - 1 - y, color);
        }
    }

    private void flood(int startX, int startY, int color) {
        int old = at(startX, startY);
        if (old == color) {
            return;
        }
        var open = new ArrayDeque<Integer>();
        open.push(startY * SIZE + startX);
        while (!open.isEmpty()) {
            int index = open.pop();
            int x = index % SIZE;
            int y = index / SIZE;
            if (pixels[index] != old || selection != null && !selection.contains(x, y)) {
                continue;
            }
            pixels[index] = color;
            if (x > 0) open.push(index - 1);
            if (x < SIZE - 1) open.push(index + 1);
            if (y > 0) open.push(index - SIZE);
            if (y < SIZE - 1) open.push(index + SIZE);
        }
        revision++;
    }

    public void replaceColor(int from, int to) {
        recolor(pixel -> pixel == from ? to : pixel);
    }

    public void recolor(IntUnaryOperator change) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                plot(x, y, change.applyAsInt(at(x, y)));
            }
        }
    }

    public void stamp(boolean[][] mask, int centerX, int centerY, int color) {
        int top = centerY - mask.length / 2;
        for (int y = 0; y < mask.length; y++) {
            int left = centerX - mask[y].length / 2;
            for (int x = 0; x < mask[y].length; x++) {
                if (mask[y][x]) {
                    put(left + x, top + y, color);
                }
            }
        }
    }

    private void rearrange(java.util.function.IntBinaryOperator source) {
        settle();
        begin();
        int[] next = new int[pixels.length];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                next[y * SIZE + x] = pixels[source.applyAsInt(x, y)];
            }
        }
        pixels = next;
        revision++;
        commit();
    }

    public void flipX() {
        rearrange((x, y) -> y * SIZE + SIZE - 1 - x);
    }

    public void flipY() {
        rearrange((x, y) -> (SIZE - 1 - y) * SIZE + x);
    }

    public void rotate() {
        rearrange((x, y) -> (SIZE - 1 - x) * SIZE + y);
    }

    public void shift(int dx, int dy) {
        rearrange((x, y) -> Math.floorMod(y - dy, SIZE) * SIZE + Math.floorMod(x - dx, SIZE));
    }

    public void lift() {
        if (selection == null || floating != null) {
            return;
        }
        begin();
        floatWidth = selection.width();
        floating = new int[floatWidth * selection.height()];
        for (int y = 0; y < selection.height(); y++) {
            for (int x = 0; x < floatWidth; x++) {
                int index = (selection.y0 + y) * SIZE + selection.x0 + x;
                floating[y * floatWidth + x] = pixels[index];
                pixels[index] = 0;
            }
        }
        floatX = selection.x0;
        floatY = selection.y0;
        revision++;
    }

    public void drift(int dx, int dy) {
        if (floating != null) {
            floatX += dx;
            floatY += dy;
            revision++;
        }
    }

    public boolean lifted() {
        return floating != null;
    }

    public int[] composed() {
        if (floating == null) {
            return pixels;
        }
        int[] shown = pixels.clone();
        paste(shown);
        return shown;
    }

    private void paste(int[] onto) {
        for (int i = 0; i < floating.length; i++) {
            int x = floatX + i % floatWidth;
            int y = floatY + i / floatWidth;
            if (inside(x, y) && floating[i] >>> 24 != 0) {
                onto[y * SIZE + x] = floating[i];
            }
        }
    }

    public Area shownSelection() {
        if (floating == null) {
            return selection;
        }
        return new Area(floatX, floatY, floatX + floatWidth - 1, floatY + floating.length / floatWidth - 1);
    }

    public void settle() {
        if (floating != null) {
            paste(pixels);
            floating = null;
            selection = null;
            revision++;
        }
        commit();
    }

    public int[] copySelection() {
        Area area = selection == null ? new Area(0, 0, SIZE - 1, SIZE - 1) : selection;
        int[] copied = new int[2 + area.width() * area.height()];
        copied[0] = area.width();
        copied[1] = area.height();
        for (int i = 2; i < copied.length; i++) {
            copied[i] = at(area.x0 + (i - 2) % area.width(), area.y0 + (i - 2) / area.width());
        }
        return copied;
    }

    public void pasteFloating(int[] copied) {
        settle();
        begin();
        floatWidth = copied[0];
        floating = Arrays.copyOfRange(copied, 2, copied.length);
        floatX = (SIZE - copied[0]) / 2;
        floatY = (SIZE - copied[1]) / 2;
        selection = null;
        revision++;
    }

    public void eraseSelection() {
        if (floating != null) {
            floating = null;
            selection = null;
        } else {
            begin();
            Area area = selection == null ? new Area(0, 0, SIZE - 1, SIZE - 1) : selection;
            for (int y = area.y0; y <= area.y1; y++) {
                Arrays.fill(pixels, y * SIZE + area.x0, y * SIZE + area.x1 + 1, 0);
            }
        }
        revision++;
        commit();
    }
}
