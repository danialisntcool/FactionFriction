package me.danialisntcool.factionfriction.core.ui;

import java.util.UUID;

public interface Canvas {
    void fill(int x, int y, int width, int height, int argb);

    void gradient(int x, int y, int width, int height, int top, int bottom);

    void text(String text, int x, int y, int argb, boolean shadow);

    void scaledText(String text, float x, float y, float scale, int argb, boolean shadow);

    int textWidth(String text);

    void image(String texture, int x, int y, int width, int height, float u0, float v0, float u1, float v1, int tint);

    void head(UUID account, int x, int y, int size);

    void clip(int x, int y, int width, int height);

    void unclip();

    void raise();
}
