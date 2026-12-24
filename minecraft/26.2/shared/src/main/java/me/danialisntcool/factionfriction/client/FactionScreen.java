package me.danialisntcool.factionfriction.client;

import com.mojang.blaze3d.platform.InputConstants;
import me.danialisntcool.factionfriction.core.ui.MainView;
import me.danialisntcool.factionfriction.core.ui.Ui;
import me.danialisntcool.factionfriction.core.ui.View;
import me.danialisntcool.factionfriction.mc.McClient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

public final class FactionScreen extends Screen {
    private static final int ESCAPE = 256;

    private final Ui ui = new Ui(FactionClient.state());
    private View view;

    public FactionScreen(View view) {
        super(Component.translatable("factionfriction." + view.title()));
        this.view = view;
    }

    public void show(View next) {
        if (next != view) {
            view.closed();
            view = next;
            ui.dismiss();
        }
    }

    public View view() {
        return view;
    }

    public Ui ui() {
        return ui;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        ui.modifiers = McClient.modifiers();
        ui.frame(new GuiCanvas(graphics), view, width, height, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean repeated) {
        ui.press(event.button());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        ui.release(event.button());
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double amount) {
        ui.scroll(amount);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == ESCAPE) {
            if (!ui.escape() && !view.escape(ui)) {
                onClose();
            }
            return true;
        }
        if (view instanceof MainView && !ui.typing() && !ui.hasOverlay() && FactionClient.menuKey(InputConstants.getKey(event))) {
            onClose();
            return true;
        }
        ui.key(event.key(), event.modifiers());
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        ui.type(event.codepoint());
        return true;
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        view.dropped(files);
    }

    @Override
    public void removed() {
        view.closed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
