package me.danialisntcool.factionfriction.client;

import me.danialisntcool.factionfriction.core.ui.Canvas;
import me.danialisntcool.factionfriction.mc.McClient;
import me.danialisntcool.factionfriction.mc.Quads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.RenderType;

import java.util.UUID;

public final class GuiCanvas implements Canvas {
    private static final int FULL_LIGHT = 0xF000F0;

    private final GuiGraphics graphics;
    private final Font font = Minecraft.getInstance().font;
    private Object layer;

    public GuiCanvas(GuiGraphics graphics) {
        this.graphics = graphics;
    }

    private void onto(Object next) {
        if (!next.equals(layer)) {
            graphics.flush();
            layer = next;
        }
    }

    @Override
    public void fill(int x, int y, int width, int height, int argb) {
        if (width > 0 && height > 0) {
            onto("fill");
            graphics.fill(x, y, x + width, y + height, argb);
        }
    }

    @Override
    public void gradient(int x, int y, int width, int height, int top, int bottom) {
        if (width > 0 && height > 0) {
            onto("fill");
            graphics.fillGradient(x, y, x + width, y + height, top, bottom);
        }
    }

    @Override
    public void text(String text, int x, int y, int argb, boolean shadow) {
        onto("text");
        graphics.drawString(font, text, x, y, argb, shadow);
    }

    @Override
    public void scaledText(String text, float x, float y, float scale, int argb, boolean shadow) {
        onto("text");
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, argb, shadow);
        graphics.pose().popPose();
    }

    @Override
    public int textWidth(String text) {
        return font.width(text);
    }

    @Override
    public void image(String texture, int x, int y, int width, int height, float u0, float v0, float u1, float v1, int tint) {
        if (width <= 0 || height <= 0 || !Textures.has(texture)) {
            return;
        }
        onto(texture);
        var buffer = graphics.bufferSource().getBuffer(RenderType.text(Textures.id(texture)));
        var pose = graphics.pose().last();
        Quads.text(buffer, pose, x, y, u0, v0, tint, FULL_LIGHT);
        Quads.text(buffer, pose, x, y + height, u0, v1, tint, FULL_LIGHT);
        Quads.text(buffer, pose, x + width, y + height, u1, v1, tint, FULL_LIGHT);
        Quads.text(buffer, pose, x + width, y, u1, v0, tint, FULL_LIGHT);
    }

    @Override
    public void head(UUID account, int x, int y, int size) {
        onto(account);
        PlayerFaceRenderer.draw(graphics, McClient.skin(account), x, y, size);
    }

    @Override
    public void clip(int x, int y, int width, int height) {
        graphics.flush();
        graphics.enableScissor(x, y, x + width, y + height);
    }

    @Override
    public void unclip() {
        graphics.flush();
        graphics.disableScissor();
    }

    @Override
    public void raise() {
        graphics.flush();
    }
}
