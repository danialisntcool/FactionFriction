package me.danialisntcool.factionfriction.core.ui;

public record Rect(int x, int y, int w, int h) {
    public int right() {
        return x + w;
    }

    public int bottom() {
        return y + h;
    }

    public boolean contains(double px, double py) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }

    public Rect inset(int all) {
        return inset(all, all, all, all);
    }

    public Rect inset(int left, int top, int right, int bottom) {
        return new Rect(x + left, y + top, Math.max(0, w - left - right), Math.max(0, h - top - bottom));
    }

    public Rect move(int dx, int dy) {
        return new Rect(x + dx, y + dy, w, h);
    }

    public Rect top(int height) {
        return new Rect(x, y, w, Math.min(h, height));
    }

    public Rect below(int height) {
        return new Rect(x, y + height, w, Math.max(0, h - height));
    }

    public Rect base(int height) {
        return new Rect(x, y + h - Math.min(h, height), w, Math.min(h, height));
    }

    public Rect left(int width) {
        return new Rect(x, y, Math.min(w, width), h);
    }

    public Rect end(int width) {
        return new Rect(x + w - Math.min(w, width), y, Math.min(w, width), h);
    }

    public Rect after(int width) {
        return new Rect(x + width, y, Math.max(0, w - width), h);
    }

    public Rect center(int width, int height) {
        return new Rect(x + (w - width) / 2, y + (h - height) / 2, width, height);
    }

    public Rect row(int index, int height, int gap) {
        return new Rect(x, y + index * (height + gap), w, height);
    }

    public Rect column(int index, int count, int gap) {
        int width = (w - gap * (count - 1)) / count;
        return new Rect(x + index * (width + gap), y, index == count - 1 ? x + w - (x + index * (width + gap)) : width, h);
    }

    public Rect intersect(Rect other) {
        int left = Math.max(x, other.x);
        int top = Math.max(y, other.y);
        return new Rect(left, top, Math.max(0, Math.min(right(), other.right()) - left), Math.max(0, Math.min(bottom(), other.bottom()) - top));
    }
}
