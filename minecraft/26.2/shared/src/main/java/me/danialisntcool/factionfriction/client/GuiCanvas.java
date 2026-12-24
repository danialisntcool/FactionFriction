package me.danialisntcool.factionfriction.client;

import me.danialisntcool.factionfriction.core.ui.Canvas;
import me.danialisntcool.factionfriction.mc.McClient;
import me.danialisntcool.factionfriction.mixin.client.GuiGraphicsAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.renderer.RenderPipelines;

import java.util.UUID;

public final class GuiCanvas implements Canvas {
    private final GuiGraphicsExtractor graphics;
    private final Font font = Minecraft.getInstance().font;

    public GuiCanvas(GuiGraphicsExtractor graphics) {
        this.graphics = graphics;
    }

    @Override
    public void fill(int x, int y, int width, int height, int argb) {
        if (width > 0 && height > 0) {
            graphics.fill(x, y, x + width, y + height, argb);
        }
    }

    @Override
    public void gradient(int x, int y, int width, int height, int top, int bottom) {
        if (width > 0 && height > 0) {
            graphics.fillGradient(x, y, x + width, y + height, top, bottom);
        }
    }

    @Override
    public void text(String text, int x, int y, int argb, boolean shadow) {
        graphics.text(font, text, x, y, argb, shadow);
    }

    @Override
    public void scaledText(String text, float x, float y, float scale, int argb, boolean shadow) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.text(font, text, 0, 0, argb, shadow);
        graphics.pose().popMatrix();
    }

    @Override
    public int textWidth(String text) {
        return font.width(text);
    }

    @Override
    public void image(String texture, int x, int y, int width, int height, float u0, float v0, float u1, float v1, int tint) {
        if (width > 0 && height > 0 && Textures.has(texture)) {
            ((GuiGraphicsAccessor) graphics).factionfriction$blit(RenderPipelines.GUI_TEXTURED, Textures.id(texture),
                x, x + width, y, y + height, u0, u1, v0, v1, tint);
        }
    }

    @Override
    public void head(UUID account, int x, int y, int size) {
        PlayerFaceExtractor.extractRenderState(graphics, McClient.skin(account), x, y, size);
    }

    @Override
    public void clip(int x, int y, int width, int height) {
        graphics.enableScissor(x, y, x + width, y + height);
    }

    @Override
    public void unclip() {
        graphics.disableScissor();
    }

    @Override
    public void raise() {
        graphics.nextStratum();
    }
}
